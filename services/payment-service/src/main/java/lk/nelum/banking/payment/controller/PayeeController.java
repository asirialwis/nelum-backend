package lk.nelum.banking.payment.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lk.nelum.banking.payment.client.StepUpClient;
import lk.nelum.banking.payment.model.Payee;
import lk.nelum.banking.payment.repository.BankRepository;
import lk.nelum.banking.payment.repository.PayeeRepository;
import lk.nelum.banking.platform.web.ApiException;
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

    private final PayeeRepository payees;
    private final BankRepository banks;
    private final StepUpClient stepUp;
    private final Clock clock;

    PayeeController(PayeeRepository payees, BankRepository banks, StepUpClient stepUp, Clock clock) {
        this.payees = payees;
        this.banks = banks;
        this.stepUp = stepUp;
        this.clock = clock;
    }

    record PayeeRequest(
            @NotBlank @Size(max = 40) String nickname,
            @NotNull @Pattern(regexp = "\\d{4}") String bankCode,
            @NotNull @Pattern(regexp = "\\d{6,20}", message = "must be 6 to 20 digits") String accountNumber,
            @NotBlank @Size(max = 80) String accountName,
            @NotNull @Pattern(regexp = "\\d{6}", message = "must be 6 digits") String code) {
    }

    record PayeeView(UUID id, String nickname, String bankCode, String accountNumber, String accountName) {

        static PayeeView of(Payee p) {
            return new PayeeView(p.getId(), p.getNickname(), p.getBankCode(), p.getAccountNumber(),
                    p.getAccountName());
        }
    }

    @GetMapping
    List<PayeeView> list(@AuthenticationPrincipal Jwt jwt) {
        return payees.findByCustomerIdOrderByNickname(CurrentCustomer.from(jwt).customerId()).stream()
                .map(PayeeView::of).toList();
    }

    /** Needs a one-time code: adding a payee is the usual first move after an account is taken over. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PayeeView add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PayeeRequest r) {
        CurrentCustomer customer = CurrentCustomer.from(jwt);
        if (!banks.existsById(r.bankCode())) {
            throw ApiException.rejected("BANK_NOT_FOUND", "That bank is not supported");
        }
        if (payees.existsByCustomerIdAndBankCodeAndAccountNumber(customer.customerId(), r.bankCode(),
                r.accountNumber())) {
            throw ApiException.conflict("PAYEE_EXISTS", "You already saved this account");
        }
        stepUp.verify(customer.userId(), r.code());
        return PayeeView.of(payees.save(new Payee(customer.customerId(), r.nickname().strip(), r.bankCode(),
                r.accountNumber(), r.accountName().strip(), clock.instant())));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        payees.delete(payees.findByIdAndCustomerId(id, CurrentCustomer.from(jwt).customerId())
                .orElseThrow(() -> ApiException.notFound("Payee")));
    }
}
