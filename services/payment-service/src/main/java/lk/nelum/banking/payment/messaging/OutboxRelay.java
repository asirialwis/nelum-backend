package lk.nelum.banking.payment.messaging;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lk.nelum.banking.payment.model.OutboxEvent;
import lk.nelum.banking.payment.repository.OutboxEventRepository;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Limit;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sends outbox rows to Kafka and marks them once the broker has confirmed. A crash in between sends the
 * event again, so consumers must ignore event ids they have already seen.
 */
@Component
public class OutboxRelay {

    private final OutboxEventRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final Clock clock;

    OutboxRelay(OutboxEventRepository outbox, KafkaTemplate<String, String> kafka, Clock clock) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 1000)
    @Transactional
    public void publish() throws Exception {
        List<UUID> ids = outbox.findUnpublishedIds(Limit.of(50));
        if (ids.isEmpty()) {
            return;
        }
        for (OutboxEvent event : outbox.lockUnpublished(ids)) {
            kafka.send(PaymentEvent.TOPIC, event.getMessageKey(), event.getPayload()).get(10, TimeUnit.SECONDS);
            event.published(clock.instant());
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class Topics {

        @Bean
        NewTopic paymentsTopic() {
            return TopicBuilder.name(PaymentEvent.TOPIC).partitions(6).build();
        }
    }
}
