package lk.nelum.banking.payment.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lk.nelum.banking.payment.model.Bank;
import lk.nelum.banking.payment.model.Biller;
import lk.nelum.banking.payment.model.Payment;
import lk.nelum.banking.payment.repository.BankRepository;
import lk.nelum.banking.payment.repository.BillerRepository;
import lk.nelum.banking.payment.repository.PaymentRepository;
import lk.nelum.banking.payment.service.PaymentService;
import lk.nelum.banking.platform.web.CurrentCustomer;
import org.springframework.data.domain.Limit;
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
@RequestMapping("/api/v1")
class PaymentController {

    private static final String ACCOUNT = "\\d{6,20}";

    private final PaymentService service;
    private final PaymentRepository payments;
    private final BankRepository banks;
    private final BillerRepository billers;

    PaymentController(PaymentService service, PaymentRepository payments, BankRepository banks,
            BillerRepository billers) {
        this.service = service;
        this.payments = payments;
        this.banks = banks;
        this.billers = billers;
    }

    record TransferRequest(
            @NotNull @Pattern(regexp = ACCOUNT) String sourceAccount,
            @NotNull @Pattern(regexp = "\\d{4}") String bankCode,
            @NotNull @Pattern(regexp = ACCOUNT, message = "must be 6 to 20 digits") String accountNumber,
            @Size(max = 80) String accountName,
            @NotNull @DecimalMin("1.00") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @Size(max = 40) @Pattern(regexp = "[\\p{L}\\p{M}\\p{N} .,/&()'-]*", message = "has unsupported characters")
            String note) {
    }

    record BillRequest(
            @NotNull @Pattern(regexp = ACCOUNT) String sourceAccount,
            @NotBlank @Size(max = 20) String billerCode,
            @NotBlank @Size(max = 40) String reference,
            @NotNull @DecimalMin("1.00") @Digits(integer = 12, fraction = 2) BigDecimal amount) {
    }

    record AuthoriseRequest(@NotNull @Pattern(regexp = "\\d{6}", message = "must be 6 digits") String code) {
    }

    record PaymentView(UUID id, Payment.Type type, Payment.Status status, String sourceAccount,
            String destinationAccount, String destinationBank, String destinationName, BigDecimal amount,
            BigDecimal fee, String currency, String note, String failureCode, Instant createdAt) {

        static PaymentView of(Payment p) {
            return new PaymentView(p.getId(), p.getType(), p.getStatus(), p.getSourceAccount(),
                    p.getDestinationAccount(), p.getDestinationBank(), p.getDestinationName(), p.getAmount(),
                    p.getFee(), p.getCurrency(), p.getNote(), p.getFailureCode(), p.getCreatedAt());
        }
    }

    @PostMapping("/payments/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    PaymentView transfer(@AuthenticationPrincipal Jwt jwt, @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @Valid @RequestBody TransferRequest r) {
        return PaymentView.of(service.createTransfer(CurrentCustomer.from(jwt), idempotencyKey.toString(),
                r.sourceAccount(), r.bankCode(), r.accountNumber(), r.accountName(), r.amount(),
                r.note() == null || r.note().isBlank() ? null : r.note().strip()));
    }

    @PostMapping("/payments/bills")
    @ResponseStatus(HttpStatus.CREATED)
    PaymentView bill(@AuthenticationPrincipal Jwt jwt, @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @Valid @RequestBody BillRequest r) {
        return PaymentView.of(service.createBill(CurrentCustomer.from(jwt), idempotencyKey.toString(),
                r.sourceAccount(), r.billerCode(), r.reference(), r.amount()));
    }

    @PostMapping("/payments/{id}/authorise")
    PaymentView authorise(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody AuthoriseRequest request) {
        return PaymentView.of(service.authorise(CurrentCustomer.from(jwt), id, request.code()));
    }

    @GetMapping("/payments/{id}")
    PaymentView get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return PaymentView.of(service.findOwn(CurrentCustomer.from(jwt), id));
    }

    @GetMapping("/payments")
    List<PaymentView> recent(@AuthenticationPrincipal Jwt jwt) {
        return payments.findByCustomerIdAndStatusNotOrderByCreatedAtDesc(CurrentCustomer.from(jwt).customerId(),
                Payment.Status.EXPIRED, Limit.of(50)).stream().map(PaymentView::of).toList();
    }

    @GetMapping("/banks")
    List<Bank> banks() {
        return banks.findAllByOrderByName();
    }

    @GetMapping("/billers")
    List<Biller> billers() {
        return billers.findAllByOrderByName();
    }
}
