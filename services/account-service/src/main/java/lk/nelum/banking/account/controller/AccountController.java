package lk.nelum.banking.account.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lk.nelum.banking.account.model.Account;
import lk.nelum.banking.account.model.Direction;
import lk.nelum.banking.account.model.LedgerEntry;
import lk.nelum.banking.account.repository.AccountRepository;
import lk.nelum.banking.account.repository.LedgerEntryRepository;
import lk.nelum.banking.platform.web.ApiException;
import lk.nelum.banking.platform.web.CurrentCustomer;
import org.springframework.data.domain.Limit;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
class AccountController {

    private static final int MAX_PAGE = 100;

    private final AccountRepository accounts;
    private final LedgerEntryRepository entries;

    AccountController(AccountRepository accounts, LedgerEntryRepository entries) {
        this.accounts = accounts;
        this.entries = entries;
    }

    record AccountView(UUID id, String accountNumber, String productName, Account.Type type, Account.Status status,
            String currency, BigDecimal balance) {

        static AccountView of(Account a) {
            return new AccountView(a.getId(), a.getAccountNumber(), a.getProductName(), a.getType(), a.getStatus(),
                    a.getCurrency(), a.getBalance());
        }
    }

    record TransactionView(long id, Direction direction, BigDecimal amount, BigDecimal balanceAfter,
            String description, Instant postedAt) {
    }

    /** @param nextBefore pass as {@code before} to get the next page; absent on the last one */
    record TransactionPage(List<TransactionView> items, Long nextBefore) {
    }

    @GetMapping
    List<AccountView> list(@AuthenticationPrincipal Jwt jwt) {
        return accounts.findByCustomerIdOrderByAccountNumber(CurrentCustomer.from(jwt).customerId()).stream()
                .map(AccountView::of).toList();
    }

    @GetMapping("/{id}")
    AccountView get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return AccountView.of(findOwn(jwt, id));
    }

    @GetMapping("/{id}/transactions")
    TransactionPage transactions(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestParam(defaultValue = "" + Long.MAX_VALUE) long before,
            @RequestParam(defaultValue = "20") int limit) {
        Account account = findOwn(jwt, id);
        int size = Math.clamp(limit, 1, MAX_PAGE);
        List<LedgerEntry> found = entries.findByAccountIdAndIdLessThanOrderByIdDesc(
                account.getId(), before, Limit.of(size + 1));
        List<TransactionView> page = found.stream().limit(size)
                .map(e -> new TransactionView(e.getId(), e.getDirection(), e.getAmount(), e.getBalanceAfter(),
                        e.getDescription(), e.getPostedAt()))
                .toList();
        return new TransactionPage(page, found.size() > size ? page.getLast().id() : null);
    }

    /** Someone else's account is "not found", not "forbidden": do not confirm that it exists. */
    private Account findOwn(Jwt jwt, UUID id) {
        return accounts.findByIdAndCustomerId(id, CurrentCustomer.from(jwt).customerId())
                .orElseThrow(() -> ApiException.notFound("Account"));
    }
}
