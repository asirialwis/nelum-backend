package lk.nelum.banking.notification.service;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lk.nelum.banking.notification.messaging.PaymentEvent;
import lk.nelum.banking.notification.model.Notification;
import lk.nelum.banking.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Turns payment events into messages the customer can read. SMS, email and push channels plug in here. */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    public List<Notification> recent(UUID customerId) {
        return notifications.findByCustomerIdOrderByCreatedAtDesc(customerId, Limit.of(50));
    }

    @Transactional
    public void markAllRead(UUID customerId) {
        notifications.markAllRead(customerId, clock.instant());
    }

    /** The same event can arrive twice; only the first one is stored. */
    public void store(PaymentEvent event) {
        if (notifications.existsByEventId(event.eventId())) {
            log.info("Event {} was already handled", event.eventId());
            return;
        }
        notifications.save(toNotification(event));
        log.info("Event {} ({}) from Kafka stored as notification", event.eventId(), event.status());
    }

    static Notification toNotification(PaymentEvent e) {
        String amount = String.format(Locale.ENGLISH, "%s %,.2f", e.currency(), e.amount());
        String title = switch (e.status()) {
            case "COMPLETED" -> "Payment sent";
            case "REVERSED" -> "Payment returned";
            default -> "Payment not sent";
        };
        String body = switch (e.status()) {
            case "COMPLETED" -> amount + " was sent to " + e.destinationName() + ".";
            case "REVERSED" -> amount + " to " + e.destinationName()
                    + " was refused by the other bank. The money and any fee are back in your account.";
            default -> "INSUFFICIENT_FUNDS".equals(e.failureCode())
                    ? amount + " to " + e.destinationName() + " was not sent because there was not enough money."
                    : amount + " to " + e.destinationName() + " was not sent. No money left your account.";
        };
        return new Notification(e.eventId(), e.customerId(), title, body, e.occurredAt());
    }
}
