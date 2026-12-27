package lk.nelum.banking.identity.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lk.nelum.banking.platform.web.CorrelationIdFilter;

@Entity
@Table(name = "auth_audit_events")
public class AuthAuditEvent {

    public enum Type {
        PASSWORD_ACCEPTED, PASSWORD_REJECTED, LOGIN_SUCCEEDED, OTP_REJECTED, USER_LOCKED,
        STEP_UP_SUCCEEDED, REFRESH_TOKEN_REUSED, LOGGED_OUT
    }

    @Id
    private UUID id;
    private UUID userId;
    @Enumerated(EnumType.STRING)
    private Type eventType;
    private String correlationId;
    private Instant occurredAt;

    protected AuthAuditEvent() {
    }

    public AuthAuditEvent(UUID userId, Type eventType, Instant occurredAt) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.eventType = eventType;
        this.correlationId = CorrelationIdFilter.current();
        this.occurredAt = occurredAt;
    }
}
