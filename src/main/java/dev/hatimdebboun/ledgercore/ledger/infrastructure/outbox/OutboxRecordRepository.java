package dev.hatimdebboun.ledgercore.ledger.infrastructure.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

interface OutboxRecordRepository extends JpaRepository<OutboxRecord, Long> {

    /** Locks and returns the oldest pending rows. */
    @Query(value = "SELECT * FROM outbox WHERE published_at IS NULL ORDER BY id LIMIT :limit FOR UPDATE",
            nativeQuery = true)
    List<OutboxRecord> lockNextBatch(@Param("limit") int limit);
}