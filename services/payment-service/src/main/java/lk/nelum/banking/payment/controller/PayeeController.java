package lk.nelum.banking.payment.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lk.nelum.banking.payment.dto.PayeeRequest;
import lk.nelum.banking.payment.dto.PayeeResponse;
import lk.nelum.banking.payment.service.PayeeService;
import lk.nelum.banking.platform.web.CurrentCustomer;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payees")
class PayeeController {

    private final PayeeService payees;

    PayeeController(PayeeService payees) {
        this.payees = payees;
    }

    @GetMapping
    List<PayeeResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return payees.findAll(CurrentCustomer.from(jwt).customerId()).stream().map(PayeeResponse::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PayeeResponse add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PayeeRequest request) {
        return PayeeResponse.of(payees.add(CurrentCustomer.from(jwt), request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        payees.remove(CurrentCustomer.from(jwt).customerId(), id);
    }
}
