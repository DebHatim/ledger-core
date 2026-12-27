package dev.hatimdebboun.ledgercore.ledger.infrastructure.eventstore;

import dev.hatimdebboun.ledgercore.ledger.application.ConcurrencyConflictException;
import dev.hatimdebboun.ledgercore.ledger.application.EventStore;
import dev.hatimdebboun.ledgercore.ledger.domain.event.AccountEvent;
import dev.hatimdebboun.ledgercore.ledger.infrastructure.outbox.OutboxWriter;
import dev.hatimdebboun.ledgercore.shared.AccountId;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** {@link EventStore} adapter backed by the PostgreSQL {@code event_store} table. */
@Component
class JpaEventStore implements EventStore {

    private static final String VERSION_CONSTRAINT = "uq_event_store_aggregate_version";

    private final EventRecordRepository repository;
    private final EventSerializer serializer;
    private final OutboxWriter outboxWriter;

    JpaEventStore(EventRecordRepository repository, EventSerializer serializer,
                  OutboxWriter outboxWriter) {
        this.repository = repository;
        this.serializer = serializer;
        this.outboxWriter = outboxWriter;
    }

    @Override
    @Transactional
    public void append(AccountId accountId, int expectedVersion, List<AccountEvent> events) {
        List<EventRecord> records = new ArrayList<>();
        int version = expectedVersion;
        for (AccountEvent event : events) {
            version++;
            records.add(new EventRecord(
                    accountId.value(),
                    version,
                    serializer.typeOf(event),
                    serializer.serialize(event),
                    event.occurredAt()));
        }
        try {
            // Flush now so a version clash surfaces here and not later at commit time
            repository.saveAllAndFlush(records);
        } catch (DataIntegrityViolationException e) {
            if (isVersionConflict(e)) {
                throw new ConcurrencyConflictException(
                        "Account " + accountId + " was modified concurrently (expected version "
                                + expectedVersion + ")", e);
            }
            throw e;
        }
        // Same transaction as the events: either both are written or none is
        for (EventRecord record : records) {
            outboxWriter.enqueue(record.getAggregateId(), record.getVersion(),
                    record.getEventType(), record.getPayload());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountEvent> load(AccountId accountId) {
        return repository.findByAggregateIdOrderByVersionAsc(accountId.value()).stream()
                .map(record -> serializer.deserialize(record.getEventType(), record.getPayload()))
                .toList();
    }

    private boolean isVersionConflict(DataIntegrityViolationException e) {
        String message = e.getMostSpecificCause().getMessage();
        return message != null && message.contains(VERSION_CONSTRAINT);
    }
}