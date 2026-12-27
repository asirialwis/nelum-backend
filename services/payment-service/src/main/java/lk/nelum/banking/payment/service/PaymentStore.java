package lk.nelum.banking.payment.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.function.Consumer;
import lk.nelum.banking.payment.config.PaymentProperties;
import lk.nelum.banking.payment.messaging.PaymentEvent;
import lk.nelum.banking.payment.model.OutboxEvent;
import lk.nelum.banking.payment.model.Payment;
import lk.nelum.banking.payment.model.Payment.Status;
import lk.nelum.banking.payment.repository.OutboxEventRepository;
import lk.nelum.banking.payment.repository.PaymentRepository;
import lk.nelum.banking.platform.web.ApiException;
import lk.nelum.banking.platform.web.CorrelationIdFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Every state change of a payment, each in its own short transaction. Remote calls happen between
 * these methods, never inside one, so a slow service cannot hold database locks.
 */
@Component
public class PaymentStore {

    private static final Logger log = LoggerFactory.getLogger(PaymentStore.class);
    private static final ZoneId BANK_ZONE = ZoneId.of("Asia/Colombo");

    private final PaymentRepository payments;
    private final OutboxEventRepository outbox;
    private final PaymentProperties properties;
    private final JsonMapper json;
    private final Clock clock;

    public PaymentStore(PaymentRepository payments, OutboxEventRepository outbox, PaymentProperties properties,
            JsonMapper json, Clock clock) {
        this.payments = payments;
        this.outbox = outbox;
        this.properties = properties;
        this.json = json;
        this.clock = clock;
    }

    @Transactional
    public Payment create(Payment.Order order, String idempotencyKey) {
        return payments.saveAndFlush(new Payment(order, idempotencyKey, clock.instant()));
    }

    /** Reserves the daily limit and moves to PROCESSING. From here the payment always reaches a final state. */
    @Transactional
    public void startProcessing(UUID id) {
        Payment payment = payments.lockById(id).orElseThrow();
        requireAuthorisable(payment);
        LocalDate day = null;
        if (payment.countsTowardsLimit()) {
            day = LocalDate.ofInstant(clock.instant(), BANK_ZONE);
            String customerId = payment.getCustomerId().toString();
            payments.ensureUsageRow(customerId, day);
            if (payments.reserveLimit(customerId, day, payment.getAmount(), properties.dailyLimit()) == 0) {
                throw ApiException.rejected("DAILY_LIMIT_EXCEEDED", "This payment goes over your daily limit");
            }
        }
        payment.startProcessing(day, clock.instant());
    }

    public void requireAuthorisable(Payment payment) {
        if (payment.getStatus() == Status.EXPIRED || payment.getStatus() == Status.PENDING_AUTHORISATION
                && payment.getCreatedAt().plus(properties.authorisationWindow()).isBefore(clock.instant())) {
            throw ApiException.rejected("PAYMENT_EXPIRED", "This payment has expired. Start again");
        }
        if (payment.getStatus() != Status.PENDING_AUTHORISATION) {
            throw ApiException.conflict("ALREADY_AUTHORISED", "This payment was already authorised");
        }
    }

    @Transactional
    public void markDebited(UUID id) {
        transition(id, Status.PROCESSING, Status.DEBITED, p -> { });
    }

    @Transactional
    public void complete(UUID id, Status from, String networkReference) {
        transition(id, from, Status.COMPLETED, p -> p.acceptedByNetwork(networkReference));
    }

    /** @param from PROCESSING becomes FAILED (no money moved); DEBITED becomes REVERSED (money returned) */
    @Transactional
    public void fail(UUID id, Status from, String failureCode) {
        Status to = from == Status.DEBITED ? Status.REVERSED : Status.FAILED;
        transition(id, from, to, p -> {
            p.failedBecause(failureCode);
            if (p.getLimitDate() != null) {
                payments.releaseLimit(p.getCustomerId().toString(), p.getLimitDate(), p.getAmount());
            }
        });
    }

    @Transactional
    public int expireUnauthorised() {
        Instant now = clock.instant();
        return payments.expireUnauthorised(now.minus(properties.authorisationWindow()), now);
    }

    /** Does nothing if another worker already moved the payment on. */
    private void transition(UUID id, Status from, Status to, Consumer<Payment> change) {
        Payment payment = payments.lockById(id).orElseThrow();
        if (payment.getStatus() != from) {
            return;
        }
        Instant now = clock.instant();
        change.accept(payment);
        payment.moveTo(to, now);
        log.info("Payment {} {} -> {}{}", id, from, to,
                payment.getFailureCode() == null ? "" : " because of " + payment.getFailureCode());
        if (to != Status.DEBITED) {
            PaymentEvent event = new PaymentEvent(UUID.randomUUID(), id, payment.getCustomerId(), to.name(),
                    payment.getType().name(), payment.getAmount(), payment.getCurrency(),
                    payment.getDestinationName(), payment.getFailureCode(), now, CorrelationIdFilter.current());
            outbox.save(new OutboxEvent(event.eventId(), payment.getCustomerId().toString(),
                    json.writeValueAsString(event), now));
        }
    }
}
