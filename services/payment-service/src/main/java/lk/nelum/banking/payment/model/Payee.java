package lk.nelum.banking.payment.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payees")
public class Payee {

    @Id
    private UUID id;
    private UUID customerId;
    private String nickname;
    private String bankCode;
    private String accountNumber;
    private String accountName;
    private Instant createdAt;

    protected Payee() {
    }

    public Payee(UUID customerId, String nickname, String bankCode, String accountNumber, String accountName,
            Instant now) {
        this.id = UUID.randomUUID();
        this.customerId = customerId;
        this.nickname = nickname;
        this.bankCode = bankCode;
        this.accountNumber = accountNumber;
        this.accountName = accountName;
        this.createdAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getNickname() {
        return nickname;
    }

    public String getBankCode() {
        return bankCode;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getAccountName() {
        return accountName;
    }
}
