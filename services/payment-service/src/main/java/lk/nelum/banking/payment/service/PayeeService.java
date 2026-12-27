package lk.nelum.banking.payment.service;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lk.nelum.banking.payment.client.StepUpClient;
import lk.nelum.banking.payment.dto.PayeeRequest;
import lk.nelum.banking.payment.model.Payee;
import lk.nelum.banking.payment.repository.BankRepository;
import lk.nelum.banking.payment.repository.PayeeRepository;
import lk.nelum.banking.platform.web.ApiException;
import lk.nelum.banking.platform.web.CurrentCustomer;
import org.springframework.stereotype.Service;

@Service
public class PayeeService {

    private final PayeeRepository payees;
    private final BankRepository banks;
    private final StepUpClient stepUp;
    private final Clock clock;

    public PayeeService(PayeeRepository payees, BankRepository banks, StepUpClient stepUp, Clock clock) {
        this.payees = payees;
        this.banks = banks;
        this.stepUp = stepUp;
        this.clock = clock;
    }

    public List<Payee> findAll(UUID customerId) {
        return payees.findByCustomerIdOrderByNickname(customerId);
    }

    /** Needs a one-time code: adding a payee is the usual first move after an account is taken over. */
    public Payee add(CurrentCustomer customer, PayeeRequest r) {
        if (!banks.existsById(r.bankCode())) {
            throw ApiException.rejected("BANK_NOT_FOUND", "That bank is not supported");
        }
        if (payees.existsByCustomerIdAndBankCodeAndAccountNumber(customer.customerId(), r.bankCode(),
                r.accountNumber())) {
            throw ApiException.conflict("PAYEE_EXISTS", "You already saved this account");
        }
        stepUp.verify(customer.userId(), r.code());
        return payees.save(new Payee(customer.customerId(), r.nickname().strip(), r.bankCode(),
                r.accountNumber(), r.accountName().strip(), clock.instant()));
    }

    public void remove(UUID customerId, UUID id) {
        payees.delete(payees.findByIdAndCustomerId(id, customerId)
                .orElseThrow(() -> ApiException.notFound("Payee")));
    }
}
