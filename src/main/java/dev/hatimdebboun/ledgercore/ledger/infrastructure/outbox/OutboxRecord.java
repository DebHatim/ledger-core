package dev.hatimdebboun.ledgercore.ledger.infrastructure.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnTransformer;

import java.time.Instant;
import java.util.UUID;

/** JPA mapping of one row of the {@code outbox} table. */
@Entity
@Table(name = "outbox")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class OutboxRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aggregate_id", nullable = false, updatable = false)
    private UUID aggregateId;

    @Column(nullable = false, updatable = false)
    private int version;

    @Column(name = "event_type", nullable = false, updatable = false)
    private String eventType;

    // Cast lets PostgreSQL accept the JSON text as a jsonb value
    @Column(nullable = false, updatable = false, columnDefinition = "jsonb")
    @ColumnTransformer(write = "?::jsonb")
    private String payload;

    // Null while the message is still pending
    @Column(name = "published_at")
    private Instant publishedAt;

    OutboxRecord(UUID aggregateId, int version, String eventType, String payload) {
        this.aggregateId = aggregateId;
        this.version = version;
        this.eventType = eventType;
        this.payload = payload;
    }

    void markPublished(Instant at) {
        this.publishedAt = at;
    }
}
