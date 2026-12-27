package lk.nelum.banking.account.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import lk.nelum.banking.account.dto.JournalRequest;
import lk.nelum.banking.account.dto.JournalRequest.Line;
import lk.nelum.banking.account.model.Account;
import lk.nelum.banking.account.model.Direction;
import lk.nelum.banking.account.model.Journal;
import lk.nelum.banking.account.model.LedgerEntry;
import lk.nelum.banking.account.repository.AccountRepository;
import lk.nelum.banking.account.repository.JournalRepository;
import lk.nelum.banking.account.repository.LedgerEntryRepository;
import lk.nelum.banking.platform.web.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The only code that changes a balance. */
@Service
public class LedgerService {

    private final AccountRepository accounts;
    private final JournalRepository journals;
    private final LedgerEntryRepository entries;
    private final Clock clock;

    public LedgerService(AccountRepository accounts, JournalRepository journals, LedgerEntryRepository entries,
            Clock clock) {
        this.accounts = accounts;
        this.journals = journals;
        this.entries = entries;
        this.clock = clock;
    }

    /**
     * Posts all lines or none. Repeating a request with the same reference returns the first result, so
     * callers can retry safely after a timeout.
     */
    @Transactional
    public UUID post(JournalRequest request) {
        requireBalanced(request);
        Map<String, Account> locked = lockAccounts(request);

        // Looked up after locking: a parallel request with the same reference has either committed by now
        // or is waiting for our locks. The UNIQUE constraint covers journals that lock nothing.
        String hash = hash(request);
        var existing = journals.findByReference(request.reference());
        if (existing.isPresent()) {
            if (!existing.get().getRequestHash().equals(hash)) {
                throw ApiException.conflict("REFERENCE_REUSED",
                        "This reference was already used for a different journal");
            }
            return existing.get().getId();
        }

        Journal journal = journals.saveAndFlush(new Journal(request.reference(), hash, clock.instant()));
        for (Line line : request.lines()) {
            Account account = locked.get(line.accountNumber());
            BigDecimal balanceAfter = account.apply(line.direction(), line.amount());
            entries.save(new LedgerEntry(journal, account, line.direction(), line.amount(), balanceAfter,
                    line.description()));
        }
        return journal.getId();
    }

    private static void requireBalanced(JournalRequest request) {
        BigDecimal sum = request.lines().stream()
                .map(l -> l.direction() == Direction.CREDIT ? l.amount() : l.amount().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.signum() != 0) {
            throw ApiException.rejected("UNBALANCED_JOURNAL", "Debits and credits must be equal");
        }
    }

    /**
     * Always locks in account-number order, so two opposite transfers cannot deadlock.
     *
     * <p>The locking query must be the first read of the row in this transaction. Read it without a lock
     * first and Hibernate hands back that cached copy after locking, with a balance that may be out of date.
     */
    private Map<String, Account> lockAccounts(JournalRequest request) {
        Map<String, Account> result = new TreeMap<>();
        request.lines().stream().map(Line::accountNumber).distinct().sorted().forEach(number -> {
            Account account = accounts.lockCustomerAccount(number)
                    .or(() -> accounts.findByAccountNumber(number)) // internal account
                    .orElseThrow(() -> ApiException.rejected("ACCOUNT_NOT_FOUND", "Account was not found"));
            result.put(number, account);
        });
        return result;
    }

    private static String hash(JournalRequest request) {
        String canonical = request.lines().stream()
                .map(l -> l.accountNumber() + "|" + l.direction() + "|"
                        + l.amount().stripTrailingZeros().toPlainString())
                .sorted()
                .collect(Collectors.joining("\n"));
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
