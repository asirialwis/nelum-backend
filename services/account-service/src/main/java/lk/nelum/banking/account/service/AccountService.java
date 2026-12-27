package lk.nelum.banking.account.service;

import java.util.List;
import java.util.UUID;
import lk.nelum.banking.account.model.Account;
import lk.nelum.banking.account.model.LedgerEntry;
import lk.nelum.banking.account.repository.AccountRepository;
import lk.nelum.banking.account.repository.LedgerEntryRepository;
import lk.nelum.banking.platform.web.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;

/** Reads accounts and their history. Balances are changed by {@link LedgerService} only. */
@Service
public class AccountService {

    private static final int MAX_PAGE = 100;

    private final AccountRepository accounts;
    private final LedgerEntryRepository entries;

    public AccountService(AccountRepository accounts, LedgerEntryRepository entries) {
        this.accounts = accounts;
        this.entries = entries;
    }

    public List<Account> findAll(UUID customerId) {
        return accounts.findByCustomerIdOrderByAccountNumber(customerId);
    }

    /** Someone else's account is "not found", not "forbidden": do not confirm that it exists. */
    public Account findOwn(UUID customerId, UUID id) {
        return accounts.findByIdAndCustomerId(id, customerId).orElseThrow(() -> ApiException.notFound("Account"));
    }

    public Slice<LedgerEntry> transactions(UUID customerId, UUID id, long before, int limit) {
        Account account = findOwn(customerId, id);
        return entries.findByAccountIdAndIdLessThanOrderByIdDesc(account.getId(), before,
                PageRequest.ofSize(Math.clamp(limit, 1, MAX_PAGE)));
    }

    /** For other services. The bank's internal accounts stay hidden. */
    public Account findCustomerAccount(String accountNumber) {
        return accounts.findByAccountNumber(accountNumber).filter(a -> !a.isInternal())
                .orElseThrow(() -> ApiException.notFound("Account"));
    }
}
