package lk.nelum.banking.payment.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * <pre>
 * PENDING_AUTHORISATION -> PROCESSING -> COMPLETED             own bank, bills
 *          |                   |-------> FAILED                ledger refused; no money moved
 *          |                   '-------> DEBITED -> COMPLETED  CEFTS accepted
 *          '-> EXPIRED                      '-----> REVERSED   CEFTS refused; money returned
 * </pre>
 */
@Entity
@Table(name = "payments")
public class Payment {

    public enum Type { OWN_ACCOUNT, INTERNAL, CEFTS, BILL }

    public enum Status { PENDING_AUTHORISATION, PROCESSING, DEBITED, COMPLETED, FAILED, REVERSED, EXPIRED }

    /** What the customer asked for, after validation. */
    public record Order(UUID customerId, Type type, String sourceAccount, String destinationAccount,
            String destinationBank, String destinationName, String billerCode, BigDecimal amount, BigDecimal fee,
            String note) {
    }

    @Id
    private UUID id;
    private UUID customerId;
    @Enumerated(EnumType.STRING)
    private Type type;
    @Enumerated(EnumType.STRING)
    private Status status;
    private String sourceAccount;
    private String destinationAccount;
    private String destinationBank;
    private String destinationName;
    private String billerCode;
    private BigDecimal amount;
    private BigDecimal fee;
    private String currency;
    private String note;
    private String idempotencyKey;
    private LocalDate limitDate;
    private String failureCode;
    private String networkReference;
    private Instant createdAt;
    private Instant updatedAt;

    protected Payment() {
    }

    public Payment(Order order, String idempotencyKey, Instant now) {
        this.id = UUID.randomUUID();
        this.customerId = order.customerId();
        this.type = order.type();
        this.status = Status.PENDING_AUTHORISATION;
        this.sourceAccount = order.sourceAccount();
        this.destinationAccount = order.destinationAccount();
        this.destinationBank = order.destinationBank();
        this.destinationName = order.destinationName();
        this.billerCode = order.billerCode();
        this.amount = order.amount();
        this.fee = order.fee();
        this.currency = "LKR";
        this.note = order.note();
        this.idempotencyKey = idempotencyKey;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public boolean isSameOrderAs(Order o) {
        return type == o.type() && sourceAccount.equals(o.sourceAccount())
                && destinationAccount.equals(o.destinationAccount())
                && Objects.equals(destinationBank, o.destinationBank())
                && Objects.equals(billerCode, o.billerCode())
                && amount.compareTo(o.amount()) == 0;
    }

    /** Moving between your own accounts is not a fraud risk, so it does not use up the limit. */
    public boolean countsTowardsLimit() {
        return type != Type.OWN_ACCOUNT;
    }

    public void startProcessing(LocalDate limitDate, Instant now) {
        this.limitDate = limitDate;
        moveTo(Status.PROCESSING, now);
    }

    public void moveTo(Status next, Instant now) {
        this.status = next;
        this.updatedAt = now;
    }

    public void failedBecause(String code) {
        this.failureCode = code;
    }

    public void acceptedByNetwork(String reference) {
        this.networkReference = reference;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public Type getType() {
        return type;
    }

    public Status getStatus() {
        return status;
    }

    public String getSourceAccount() {
        return sourceAccount;
    }

    public String getDestinationAccount() {
        return destinationAccount;
    }

    public String getDestinationBank() {
        return destinationBank;
    }

    public String getDestinationName() {
        return destinationName;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getFee() {
        return fee;
    }

    public String getCurrency() {
        return currency;
    }

    public String getNote() {
        return note;
    }

    public LocalDate getLimitDate() {
        return limitDate;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
