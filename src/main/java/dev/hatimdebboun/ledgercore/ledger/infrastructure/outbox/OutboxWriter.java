package dev.hatimdebboun.ledgercore.ledger.infrastructure.outbox;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Queues events to be published to Kafka. */
@Component
public class OutboxWriter {

    private final OutboxRecordRepository repository;

    OutboxWriter(OutboxRecordRepository repository) {
        this.repository = repository;
    }

    /**
     * MANDATORY: Must run inside the same transaction that saves the events, so both are saved together or neither is.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(UUID aggregateId, int version, String eventType, String payload) {
        repository.save(new OutboxRecord(aggregateId, version, eventType, payload));
    }
}