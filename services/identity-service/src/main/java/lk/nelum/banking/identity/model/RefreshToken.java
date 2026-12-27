package lk.nelum.banking.identity.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Only the SHA-256 of the token is stored. Every token in one login shares a {@code sessionId}. */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    private UUID id;
    private UUID sessionId;
    private UUID userId;
    private String tokenHash;
    private Instant sessionStartedAt;
    private Instant expiresAt;
    private Instant rotatedAt;
    private Instant revokedAt;

    protected RefreshToken() {
    }

    public RefreshToken(UUID sessionId, UUID userId, String tokenHash, Instant sessionStartedAt, Instant expiresAt) {
        this.id = UUID.randomUUID();
        this.sessionId = sessionId;
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.sessionStartedAt = sessionStartedAt;
        this.expiresAt = expiresAt;
    }

    public boolean isLive(Instant now) {
        return revokedAt == null && now.isBefore(expiresAt);
    }

    public void rotate(Instant now) {
        if (rotatedAt == null) {
            rotatedAt = now;
        }
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getUserId() {
        return userId;
    }

    public Instant getSessionStartedAt() {
        return sessionStartedAt;
    }

    public Instant getRotatedAt() {
        return rotatedAt;
    }
}
