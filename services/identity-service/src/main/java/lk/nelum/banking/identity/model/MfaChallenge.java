package lk.nelum.banking.identity.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Proof that the password step succeeded; exchanged together with a one-time code for a session. */
@Entity
@Table(name = "mfa_challenges")
public class MfaChallenge {

    @Id
    private UUID id;
    private UUID userId;
    private Instant expiresAt;
    private Instant consumedAt;

    protected MfaChallenge() {
    }

    public MfaChallenge(UUID userId, Instant expiresAt) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.expiresAt = expiresAt;
    }

    public boolean isUsable(Instant now) {
        return consumedAt == null && now.isBefore(expiresAt);
    }

    public void consume(Instant now) {
        consumedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
