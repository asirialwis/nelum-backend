package lk.nelum.banking.account.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lk.nelum.banking.platform.web.ApiException;

@Entity
@Table(name = "accounts")
public class Account {

    public enum Type { SAVINGS, CURRENT, INTERNAL }

    public enum Status { ACTIVE, FROZEN, CLOSED }

    @Id
    private UUID id;
    private String accountNumber;
    private UUID customerId;
    private String holderName;
    private String productName;
    @Enumerated(EnumType.STRING)
    private Type type;
    @Enumerated(EnumType.STRING)
    private Status status;
    private String currency;
    private BigDecimal balance;
    private Instant createdAt;

    protected Account() {
    }

    public Account(String accountNumber, UUID customerId, String holderName, String productName, Type type,
            BigDecimal balance, Instant now) {
        this.id = UUID.randomUUID();
        this.accountNumber = accountNumber;
        this.customerId = customerId;
        this.holderName = holderName;
        this.productName = productName;
        this.type = type;
        this.status = Status.ACTIVE;
        this.currency = "LKR";
        this.balance = balance;
        this.createdAt = now;
    }

    /**
     * Applies one ledger line. The caller must hold the row lock.
     *
     * @return the new balance, or null for internal accounts, which do not keep one
     */
    public BigDecimal apply(Direction direction, BigDecimal amount) {
        if (status != Status.ACTIVE) {
            throw ApiException.rejected("ACCOUNT_NOT_ACTIVE", "Account " + accountNumber + " is not active");
        }
        if (isInternal()) {
            return null;
        }
        BigDecimal next = direction == Direction.CREDIT ? balance.add(amount) : balance.subtract(amount);
        if (next.signum() < 0) {
            throw ApiException.rejected("INSUFFICIENT_FUNDS", "There is not enough money in the account");
        }
        balance = next;
        return balance;
    }

    public boolean isInternal() {
        return type == Type.INTERNAL;
    }

    public UUID getId() {
        return id;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getHolderName() {
        return holderName;
    }

    public String getProductName() {
        return productName;
    }

    public Type getType() {
        return type;
    }

    public Status getStatus() {
        return status;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getBalance() {
        return balance;
    }
}
