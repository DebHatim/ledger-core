package dev.hatimdebboun.ledgercore.ledger.infrastructure.outbox;

import dev.hatimdebboun.ledgercore.ledger.domain.Clock;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Background job that publishes pending outbox rows to Kafka.
 *
 * <p>Delivery is at least once: if the application dies after Kafka acknowledged a
 * message but before the row is marked as published, the message is sent again.
 * Consumers can detect duplicates with the {@code event-id} header.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "ledger.outbox.publisher.enabled", havingValue = "true", matchIfMissing = true)
class OutboxPublisher {

    private static final int BATCH_SIZE = 100;
    private static final long SEND_TIMEOUT_MS = 5_000;

    private final OutboxRecordRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Clock clock;

    OutboxPublisher(OutboxRecordRepository repository, KafkaTemplate<String, String> kafkaTemplate,
                    Clock clock) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${ledger.outbox.poll-interval:PT1S}")
    @Transactional
    public void publishPending() {
        for (OutboxRecord record : repository.lockNextBatch(BATCH_SIZE)) {
            if (!send(record)) {
                // Keep the order: stop at the first failure. The rows already sent stay
                // marked as published and the rest is retried on the next run.
                return;
            }
            record.markPublished(clock.now());
        }
    }

    private boolean send(OutboxRecord record) {
        ProducerRecord<String, String> message = new ProducerRecord<>(
                OutboxConfiguration.ACCOUNT_EVENTS_TOPIC,
                record.getAggregateId().toString(),
                record.getPayload());
        message.headers().add("event-type", record.getEventType().getBytes(StandardCharsets.UTF_8));
        message.headers().add("event-id",
                (record.getAggregateId() + ":" + record.getVersion()).getBytes(StandardCharsets.UTF_8));
        try {
            kafkaTemplate.send(message).get(SEND_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException | TimeoutException e) {
            log.warn("Could not publish outbox record {} ({}); it will be retried",
                    record.getId(), e.toString());
            return false;
        }
    }
}