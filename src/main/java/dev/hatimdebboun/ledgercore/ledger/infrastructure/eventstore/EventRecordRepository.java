package dev.hatimdebboun.ledgercore.ledger.infrastructure.eventstore;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

interface EventRecordRepository extends JpaRepository<EventRecord, Long> {

    List<EventRecord> findByAggregateIdOrderByVersionAsc(UUID aggregateId);

    // FundsReserved is the stored name of the event that starts an outgoing transfer
    @Query("select count(e) from EventRecord e where e.aggregateId = :aggregateId "
            + "and e.eventType = 'FundsReserved' and e.occurredAt >= :since")
    long countReservationsSince(@Param("aggregateId") UUID aggregateId,
                                @Param("since") Instant since);
}
