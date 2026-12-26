package lk.nelum.banking.payment;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    private UUID id;
    private String messageKey;
    private String payload;
    private Instant createdAt;
    private Instant publishedAt;

    protected OutboxEvent() {
    }

    OutboxEvent(UUID id, String messageKey, String payload, Instant now) {
        this.id = id;
        this.messageKey = messageKey;
        this.payload = payload;
        this.createdAt = now;
    }

    void published(Instant now) {
        publishedAt = now;
    }

    String getMessageKey() {
        return messageKey;
    }

    String getPayload() {
        return payload;
    }
}
