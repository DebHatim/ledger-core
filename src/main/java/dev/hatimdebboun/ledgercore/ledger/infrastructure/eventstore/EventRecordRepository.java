package dev.hatimdebboun.ledgercore.ledger.infrastructure.eventstore;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface EventRecordRepository extends JpaRepository<EventRecord, Long> {

    List<EventRecord> findByAggregateIdOrderByVersionAsc(UUID aggregateId);
}
