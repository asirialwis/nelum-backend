package lk.nelum.banking.payment;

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

    Payee(UUID customerId, String nickname, String bankCode, String accountNumber, String accountName, Instant now) {
        this.id = UUID.randomUUID();
        this.customerId = customerId;
        this.nickname = nickname;
        this.bankCode = bankCode;
        this.accountNumber = accountNumber;
        this.accountName = accountName;
        this.createdAt = now;
    }

    UUID getId() {
        return id;
    }

    String getNickname() {
        return nickname;
    }

    String getBankCode() {
        return bankCode;
    }

    String getAccountNumber() {
        return accountNumber;
    }

    String getAccountName() {
        return accountName;
    }
}
