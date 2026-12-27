package lk.nelum.banking.identity.model;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.OptionalLong;
import java.util.UUID;
import lk.nelum.banking.identity.converter.TotpSecretConverter;
import lk.nelum.banking.identity.security.Totp;

@Entity
@Table(name = "users")
public class User {

    @Id
    private UUID id;
    private UUID customerId;
    private String username;
    private String passwordHash;
    @Column(name = "totp_secret_enc")
    @Convert(converter = TotpSecretConverter.class)
    private String totpSecret;
    private long totpLastStep;
    private int failedAttempts;
    private Instant lockedUntil;
    private boolean enabled;
    private Instant createdAt;

    protected User() {
    }

    public User(UUID id, UUID customerId, String username, String passwordHash, String totpSecret, Instant now) {
        this.id = id;
        this.customerId = customerId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.totpSecret = totpSecret;
        this.enabled = true;
        this.createdAt = now;
    }

    public boolean canAuthenticate(Instant now) {
        return enabled && (lockedUntil == null || !now.isBefore(lockedUntil));
    }

    /** @return true if this failure locked the user */
    public boolean recordFailure(int maxAttempts, Duration lockDuration, Instant now) {
        failedAttempts++;
        if (failedAttempts < maxAttempts) {
            return false;
        }
        failedAttempts = 0;
        lockedUntil = now.plus(lockDuration);
        return true;
    }

    /** Checks a one-time code and burns it. Only a complete factor resets the failure counter. */
    public boolean useTotp(String code, Instant now) {
        OptionalLong step = Totp.verify(totpSecret, code, now, totpLastStep);
        if (step.isEmpty()) {
            return false;
        }
        totpLastStep = step.getAsLong();
        failedAttempts = 0;
        return true;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getPasswordHash() {
        return passwordHash;
    }
}
