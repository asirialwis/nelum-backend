package lk.nelum.banking.notification.dto;

import java.time.Instant;
import java.util.UUID;
import lk.nelum.banking.notification.model.Notification;

public record NotificationResponse(UUID id, String title, String body, Instant createdAt, boolean read) {

    public static NotificationResponse of(Notification n) {
        return new NotificationResponse(n.getId(), n.getTitle(), n.getBody(), n.getCreatedAt(),
                n.getReadAt() != null);
    }
}
