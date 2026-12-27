package lk.nelum.banking.payment.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Public contract of topic {@code nelum.payments.v1}. Add fields freely; never rename or remove them. */
public record PaymentEvent(UUID eventId, UUID paymentId, UUID customerId, String status, String paymentType,
        BigDecimal amount, String currency, String destinationName, String failureCode, Instant occurredAt,
        String correlationId) {

    public static final String TOPIC = "nelum.payments.v1";
}
