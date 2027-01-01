package dev.hatimdebboun.ledgercore.accounts.infrastructure;

import dev.hatimdebboun.ledgercore.accounts.application.AccountBalanceRepository;
import dev.hatimdebboun.ledgercore.accounts.application.BalanceQuery;
import dev.hatimdebboun.ledgercore.accounts.application.ProjectBalanceHandler;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/** Wires the accounts context, application classes, dead-letter topic and error handling. */
@Configuration
class AccountsConfiguration {

    static final String ACCOUNT_EVENTS_DEAD_LETTER_TOPIC = "ledger.account-events.DLT";

    @Bean
    ProjectBalanceHandler projectBalanceHandler(AccountBalanceRepository balances) {
        return new ProjectBalanceHandler(balances);
    }

    @Bean
    BalanceQuery balanceQuery(AccountBalanceRepository balances) {
        return new BalanceQuery(balances);
    }

    @Bean
    NewTopic accountEventsDeadLetterTopic() {
        // Same number of partitions as the main topic, because messages keep their partition
        return TopicBuilder.name(ACCOUNT_EVENTS_DEAD_LETTER_TOPIC).partitions(3).replicas(1).build();
    }

    /**
     * An event that cannot be applied is retried a few times and then moved to the dead-letter topic.
     */
    @Bean
    DefaultErrorHandler accountsErrorHandler(
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${accounts.read-model.retry-interval-ms:1000}") long retryIntervalMs) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, exception) ->
                        new TopicPartition(ACCOUNT_EVENTS_DEAD_LETTER_TOPIC, record.partition()));
        return new DefaultErrorHandler(recoverer, new FixedBackOff(retryIntervalMs, 4));
    }
}
