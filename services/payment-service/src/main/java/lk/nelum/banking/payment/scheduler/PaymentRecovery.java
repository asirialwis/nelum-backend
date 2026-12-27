package lk.nelum.banking.payment.scheduler;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import lk.nelum.banking.payment.model.Payment.Status;
import lk.nelum.banking.payment.repository.PaymentRepository;
import lk.nelum.banking.payment.service.PaymentProcessor;
import lk.nelum.banking.payment.service.PaymentStore;
import lk.nelum.banking.platform.web.CorrelationIdFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Finishes payments that were interrupted by a crash or a timeout. Safe to run on every instance. */
@Component
class PaymentRecovery {

    private static final Logger log = LoggerFactory.getLogger(PaymentRecovery.class);
    /** Longer than a normal request can take, so work still in progress is left alone. */
    private static final Duration STUCK_AFTER = Duration.ofSeconds(60);

    private final PaymentRepository payments;
    private final PaymentProcessor processor;
    private final PaymentStore store;
    private final Clock clock;

    PaymentRecovery(PaymentRepository payments, PaymentProcessor processor, PaymentStore store, Clock clock) {
        this.payments = payments;
        this.processor = processor;
        this.store = store;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
    void resumeStuckPayments() {
        payments.findStuck(List.of(Status.PROCESSING, Status.DEBITED), clock.instant().minus(STUCK_AFTER),
                Limit.of(50)).forEach(id -> CorrelationIdFilter.runWith(id.toString(), () -> resume(id)));
    }

    /** The original request is over, so the payment id serves as correlation id. */
    private void resume(UUID id) {
        try {
            log.info("Resuming payment {}", id);
            processor.process(id);
        } catch (RuntimeException e) {
            log.warn("Payment {} is still unresolved: {}", id, e.toString());
        }
    }

    @Scheduled(fixedDelay = 60_000)
    void expireUnauthorisedPayments() {
        store.expireUnauthorised();
    }
}
