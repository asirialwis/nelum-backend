package lk.nelum.banking.account.controller;

import java.util.List;
import java.util.UUID;
import lk.nelum.banking.account.dto.AccountResponse;
import lk.nelum.banking.account.dto.TransactionPageResponse;
import lk.nelum.banking.account.service.AccountService;
import lk.nelum.banking.platform.web.CurrentCustomer;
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

    private final AccountService accounts;

    AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    List<AccountResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return accounts.findAll(CurrentCustomer.from(jwt).customerId()).stream().map(AccountResponse::of).toList();
    }

    @GetMapping("/{id}")
    AccountResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return AccountResponse.of(accounts.findOwn(CurrentCustomer.from(jwt).customerId(), id));
    }

    @GetMapping("/{id}/transactions")
    TransactionPageResponse transactions(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestParam(defaultValue = "" + Long.MAX_VALUE) long before,
            @RequestParam(defaultValue = "20") int limit) {
        return TransactionPageResponse.of(
                accounts.transactions(CurrentCustomer.from(jwt).customerId(), id, before, limit));
    }
}
