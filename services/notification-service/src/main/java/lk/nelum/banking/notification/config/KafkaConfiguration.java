package lk.nelum.banking.notification.config;

import static lk.nelum.banking.notification.messaging.PaymentEventListener.TOPIC;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
class KafkaConfiguration {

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
