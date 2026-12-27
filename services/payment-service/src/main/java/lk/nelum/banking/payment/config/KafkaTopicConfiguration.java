package lk.nelum.banking.payment.config;

import lk.nelum.banking.payment.messaging.PaymentEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration(proxyBeanMethods = false)
class KafkaTopicConfiguration {

    @Bean
    NewTopic paymentsTopic() {
        return TopicBuilder.name(PaymentEvent.TOPIC).partitions(6).build();
    }
}
