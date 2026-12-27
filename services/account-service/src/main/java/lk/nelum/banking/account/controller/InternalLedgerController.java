package lk.nelum.banking.account.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import lk.nelum.banking.account.dto.JournalRequest;
import lk.nelum.banking.account.model.Account;
import lk.nelum.banking.account.repository.AccountRepository;
import lk.nelum.banking.account.service.LedgerService;
import lk.nelum.banking.platform.web.ApiException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** For other services only. The gateway has no route here and customer tokens are refused. */
@RestController
@RequestMapping("/internal/v1")
class InternalLedgerController {

    private final LedgerService ledger;
    private final AccountRepository accounts;

    InternalLedgerController(LedgerService ledger, AccountRepository accounts) {
        this.ledger = ledger;
        this.accounts = accounts;
    }

    record JournalResult(UUID journalId) {
    }

    record AccountSummary(String accountNumber, UUID customerId, String holderName, boolean active, String currency) {
    }

    @PostMapping("/journals")
    @PreAuthorize("hasAuthority('SCOPE_ledger.post')")
    JournalResult post(@Valid @RequestBody JournalRequest request) {
        return new JournalResult(ledger.post(request));
    }

    @GetMapping("/accounts/{accountNumber}")
    @PreAuthorize("hasAuthority('SCOPE_accounts.lookup')")
    AccountSummary lookup(@PathVariable String accountNumber) {
        return accounts.findByAccountNumber(accountNumber).filter(a -> !a.isInternal())
                .map(a -> new AccountSummary(a.getAccountNumber(), a.getCustomerId(), a.getHolderName(),
                        a.getStatus() == Account.Status.ACTIVE, a.getCurrency()))
                .orElseThrow(() -> ApiException.notFound("Account"));
    }
}
