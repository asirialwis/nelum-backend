package lk.nelum.banking.account.controller;

import jakarta.validation.Valid;
import lk.nelum.banking.account.dto.AccountSummaryResponse;
import lk.nelum.banking.account.dto.JournalRequest;
import lk.nelum.banking.account.dto.JournalResponse;
import lk.nelum.banking.account.service.AccountService;
import lk.nelum.banking.account.service.LedgerService;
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
    private final AccountService accounts;

    InternalLedgerController(LedgerService ledger, AccountService accounts) {
        this.ledger = ledger;
        this.accounts = accounts;
    }

    @PostMapping("/journals")
    @PreAuthorize("hasAuthority('SCOPE_ledger.post')")
    JournalResponse post(@Valid @RequestBody JournalRequest request) {
        return new JournalResponse(ledger.post(request));
    }

    @GetMapping("/accounts/{accountNumber}")
    @PreAuthorize("hasAuthority('SCOPE_accounts.lookup')")
    AccountSummaryResponse lookup(@PathVariable String accountNumber) {
        return AccountSummaryResponse.of(accounts.findCustomerAccount(accountNumber));
    }
}
