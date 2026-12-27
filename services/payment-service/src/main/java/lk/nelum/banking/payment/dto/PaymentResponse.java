package lk.nelum.banking.payment.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lk.nelum.banking.payment.model.Payment;

public record PaymentResponse(UUID id, Payment.Type type, Payment.Status status, String sourceAccount,
        String destinationAccount, String destinationBank, String destinationName, BigDecimal amount,
        BigDecimal fee, String currency, String note, String failureCode, Instant createdAt) {

    public static PaymentResponse of(Payment p) {
        return new PaymentResponse(p.getId(), p.getType(), p.getStatus(), p.getSourceAccount(),
                p.getDestinationAccount(), p.getDestinationBank(), p.getDestinationName(), p.getAmount(),
                p.getFee(), p.getCurrency(), p.getNote(), p.getFailureCode(), p.getCreatedAt());
    }
}
