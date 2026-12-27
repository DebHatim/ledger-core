package dev.hatimdebboun.ledgercore.ledger.infrastructure.outbox;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Kafka topic definition and scheduling support for the outbox publisher. */
@Configuration
@EnableScheduling
class OutboxConfiguration {

    static final String ACCOUNT_EVENTS_TOPIC = "ledger.account-events";

    @Bean
    NewTopic accountEventTopic() {
        return TopicBuilder.name(ACCOUNT_EVENTS_TOPIC).partitions(3).replicas(1).build();
    }
}
