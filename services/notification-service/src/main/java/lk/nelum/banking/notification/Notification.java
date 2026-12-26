package lk.nelum.banking.notification;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    private UUID id;
    private UUID eventId;
    private UUID customerId;
    private String title;
    private String body;
    private Instant createdAt;
    private Instant readAt;

    protected Notification() {
    }

    Notification(UUID eventId, UUID customerId, String title, String body, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.eventId = eventId;
        this.customerId = customerId;
        this.title = title;
        this.body = body;
        this.createdAt = createdAt;
    }

    UUID getId() {
        return id;
    }

    String getTitle() {
        return title;
    }

    String getBody() {
        return body;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    Instant getReadAt() {
        return readAt;
    }
}
