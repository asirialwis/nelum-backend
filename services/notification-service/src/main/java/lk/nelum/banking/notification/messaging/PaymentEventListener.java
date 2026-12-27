package lk.nelum.banking.notification.messaging;

import java.util.Locale;
import lk.nelum.banking.notification.model.Notification;
import lk.nelum.banking.notification.repository.NotificationRepository;
import lk.nelum.banking.platform.web.CorrelationIdFilter;
import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.FixedBackOff;
import tools.jackson.databind.json.JsonMapper;

/** Turns payment events into messages the customer can read. SMS, email and push channels plug in here. */
@Component
public class PaymentEventListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventListener.class);
    static final String TOPIC = "nelum.payments.v1";

    private final NotificationRepository notifications;
    private final JsonMapper json;

    PaymentEventListener(NotificationRepository notifications, JsonMapper json) {
        this.notifications = notifications;
        this.json = json;
    }

    @KafkaListener(topics = TOPIC)
    void on(String message) {
        PaymentEvent event = json.readValue(message, PaymentEvent.class);
        CorrelationIdFilter.runWith(event.correlationId(), () -> store(event));
    }

    private void store(PaymentEvent event) {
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

    @Configuration(proxyBeanMethods = false)
    static class KafkaConfiguration {

        /** Three quick retries, then park the message so that it does not block the ones behind it. */
        @Bean
        CommonErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
            return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafka), new FixedBackOff(1000, 3));
        }

        /** Declared by the consumer as well, so the services can start in any order. */
        @Bean
        NewTopic paymentsTopic() {
            return TopicBuilder.name(TOPIC).partitions(6).build();
        }

        @Bean
        NewTopic deadLetterTopic() {
            return TopicBuilder.name(TOPIC + "-dlt").partitions(6).build();
        }
    }
}
