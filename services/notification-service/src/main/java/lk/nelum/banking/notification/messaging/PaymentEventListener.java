package lk.nelum.banking.notification.messaging;

import lk.nelum.banking.notification.service.NotificationService;
import lk.nelum.banking.platform.web.CorrelationIdFilter;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class PaymentEventListener {

    public static final String TOPIC = "nelum.payments.v1";

    private final NotificationService notifications;
    private final JsonMapper json;

    public PaymentEventListener(NotificationService notifications, JsonMapper json) {
        this.notifications = notifications;
        this.json = json;
    }

    @KafkaListener(topics = TOPIC)
    void on(String message) {
        PaymentEvent event = json.readValue(message, PaymentEvent.class);
        CorrelationIdFilter.runWith(event.correlationId(), () -> notifications.store(event));
    }
}
