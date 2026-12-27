package lk.nelum.banking.payment.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lk.nelum.banking.payment.client.LedgerClient;
import lk.nelum.banking.payment.client.LedgerClient.AccountSummary;
import lk.nelum.banking.payment.client.StepUpClient;
import lk.nelum.banking.payment.config.PaymentProperties;
import lk.nelum.banking.payment.model.Biller;
import lk.nelum.banking.payment.model.Payment;
import lk.nelum.banking.payment.repository.BankRepository;
import lk.nelum.banking.payment.repository.BillerRepository;
import lk.nelum.banking.payment.repository.PaymentRepository;
import lk.nelum.banking.platform.web.ApiException;
import lk.nelum.banking.platform.web.CurrentCustomer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/** Two steps: create a payment and show it for review, then authorise exactly that payment with a code. */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final BankRepository banks;
    private final BillerRepository billers;
    private final PaymentStore store;
    private final PaymentProcessor processor;
    private final LedgerClient ledger;
    private final StepUpClient stepUp;
    private final PaymentProperties properties;

    public PaymentService(PaymentRepository payments, BankRepository banks, BillerRepository billers,
            PaymentStore store, PaymentProcessor processor, LedgerClient ledger, StepUpClient stepUp,
            PaymentProperties properties) {
        this.payments = payments;
        this.banks = banks;
        this.billers = billers;
        this.store = store;
        this.processor = processor;
        this.ledger = ledger;
        this.stepUp = stepUp;
        this.properties = properties;
    }

    public Payment createTransfer(CurrentCustomer customer, String idempotencyKey, String sourceAccount,
            String bankCode, String accountNumber, String accountName, BigDecimal amount, String note) {
        requireOwnActiveAccount(customer, sourceAccount);
        if (sourceAccount.equals(accountNumber) && bankCode.equals(properties.ownBankCode())) {
            throw ApiException.rejected("SAME_ACCOUNT", "Choose a different account to send to");
        }
        Payment.Type type;
        String name = accountName;
        BigDecimal fee = BigDecimal.ZERO;
        if (bankCode.equals(properties.ownBankCode())) {
            AccountSummary destination = ledger.find(accountNumber).filter(AccountSummary::active)
                    .orElseThrow(() -> ApiException.rejected("PAYEE_NOT_FOUND", "There is no such account at Nelum"));
            // The real holder's name, so the customer can spot a wrong account number when reviewing.
            name = destination.holderName();
            type = destination.customerId().equals(customer.customerId())
                    ? Payment.Type.OWN_ACCOUNT : Payment.Type.INTERNAL;
        } else {
            if (!banks.existsById(bankCode)) {
                throw ApiException.rejected("BANK_NOT_FOUND", "That bank is not supported");
            }
            if (name == null || name.isBlank()) {
                throw ApiException.rejected("NAME_REQUIRED", "Enter the account holder's name");
            }
            if (amount.compareTo(properties.ceftsMaxAmount()) > 0) {
                throw ApiException.rejected("CEFTS_LIMIT_EXCEEDED", "This is more than CEFTS allows per transfer");
            }
            type = Payment.Type.CEFTS;
            fee = properties.ceftsFee();
        }
        return create(new Payment.Order(customer.customerId(), type, sourceAccount, accountNumber, bankCode,
                name, null, amount, fee, note), idempotencyKey);
    }

    public Payment createBill(CurrentCustomer customer, String idempotencyKey, String sourceAccount,
            String billerCode, String reference, BigDecimal amount) {
        requireOwnActiveAccount(customer, sourceAccount);
        Biller biller = billers.findById(billerCode)
                .orElseThrow(() -> ApiException.rejected("BILLER_NOT_FOUND", "That biller is not supported"));
        if (!biller.accepts(reference)) {
            throw ApiException.rejected("INVALID_BILL_REFERENCE",
                    biller.getReferenceLabel() + " is not in the format " + biller.getName() + " uses");
        }
        return create(new Payment.Order(customer.customerId(), Payment.Type.BILL, sourceAccount, reference, null,
                biller.getName(), billerCode, amount, BigDecimal.ZERO, null), idempotencyKey);
    }

    /**
     * Returns as soon as the outcome is known. If a remote call gives no answer the payment is returned as
     * PROCESSING or DEBITED and finishes in the background.
     */
    public Payment authorise(CurrentCustomer customer, UUID id, String code) {
        store.requireAuthorisable(findOwn(customer, id));
        stepUp.verify(customer.userId(), code);
        store.startProcessing(id);
        try {
            processor.process(id);
        } catch (RuntimeException e) {
            log.warn("Payment {} has no final outcome yet, recovery will continue it: {}", id, e.toString());
        }
        return findOwn(customer, id);
    }

    public List<Payment> recent(UUID customerId) {
        return payments.findByCustomerIdAndStatusNotOrderByCreatedAtDesc(customerId, Payment.Status.EXPIRED,
                Limit.of(50));
    }

    public Payment findOwn(CurrentCustomer customer, UUID id) {
        return payments.findByIdAndCustomerId(id, customer.customerId())
                .orElseThrow(() -> ApiException.notFound("Payment"));
    }

    /** A repeated idempotency key returns the first payment, so a double click cannot pay twice. */
    private Payment create(Payment.Order order, String idempotencyKey) {
        try {
            return payments.findByCustomerIdAndIdempotencyKey(order.customerId(), idempotencyKey)
                    .map(existing -> sameOrder(existing, order))
                    .orElseGet(() -> store.create(order, idempotencyKey));
        } catch (DataIntegrityViolationException e) { // the same request arrived twice at once
            return payments.findByCustomerIdAndIdempotencyKey(order.customerId(), idempotencyKey)
                    .map(existing -> sameOrder(existing, order))
                    .orElseThrow(() -> e);
        }
    }

    private static Payment sameOrder(Payment existing, Payment.Order order) {
        if (!existing.isSameOrderAs(order)) {
            throw ApiException.conflict("IDEMPOTENCY_KEY_REUSED",
                    "This idempotency key was already used for a different payment");
        }
        return existing;
    }

    private void requireOwnActiveAccount(CurrentCustomer customer, String accountNumber) {
        AccountSummary source = ledger.find(accountNumber)
                .filter(a -> a.customerId().equals(customer.customerId()))
                .orElseThrow(() -> ApiException.notFound("Account"));
        if (!source.active()) {
            throw ApiException.rejected("ACCOUNT_NOT_ACTIVE", "This account cannot be used for payments");
        }
    }
}
