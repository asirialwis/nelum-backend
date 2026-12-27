package lk.nelum.banking.payment.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lk.nelum.banking.payment.dto.AuthoriseRequest;
import lk.nelum.banking.payment.dto.BillRequest;
import lk.nelum.banking.payment.dto.PaymentResponse;
import lk.nelum.banking.payment.dto.TransferRequest;
import lk.nelum.banking.payment.service.PaymentService;
import lk.nelum.banking.platform.web.CurrentCustomer;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
class PaymentController {

    private final PaymentService payments;

    PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    @GetMapping
    List<PaymentResponse> recent(@AuthenticationPrincipal Jwt jwt) {
        return payments.recent(CurrentCustomer.from(jwt).customerId()).stream().map(PaymentResponse::of).toList();
    }

    @GetMapping("/{id}")
    PaymentResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return PaymentResponse.of(payments.findOwn(CurrentCustomer.from(jwt), id));
    }

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    PaymentResponse transfer(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Idempotency-Key") UUID idempotencyKey, @Valid @RequestBody TransferRequest r) {
        return PaymentResponse.of(payments.createTransfer(CurrentCustomer.from(jwt), idempotencyKey.toString(),
                r.sourceAccount(), r.bankCode(), r.accountNumber(), r.accountName(), r.amount(),
                r.note() == null || r.note().isBlank() ? null : r.note().strip()));
    }

    @PostMapping("/bills")
    @ResponseStatus(HttpStatus.CREATED)
    PaymentResponse bill(@AuthenticationPrincipal Jwt jwt, @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @Valid @RequestBody BillRequest r) {
        return PaymentResponse.of(payments.createBill(CurrentCustomer.from(jwt), idempotencyKey.toString(),
                r.sourceAccount(), r.billerCode(), r.reference(), r.amount()));
    }

    @PostMapping("/{id}/authorise")
    PaymentResponse authorise(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody AuthoriseRequest request) {
        return PaymentResponse.of(payments.authorise(CurrentCustomer.from(jwt), id, request.code()));
    }
}
