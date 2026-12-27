package lk.nelum.banking.notification.messaging;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** This service's own view of topic {@code nelum.payments.v1}: only the fields it uses, no shared library. */
public record PaymentEvent(UUID eventId, UUID customerId, String status, BigDecimal amount, String currency,
        String destinationName, String failureCode, Instant occurredAt, String correlationId) {
}
