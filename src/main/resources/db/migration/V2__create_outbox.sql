-- Transactional outbox: one pending message per persisted event, written in the same
-- transaction as the event_store rows and published to Kafka by a background job.
CREATE TABLE outbox (
                        id            BIGSERIAL    PRIMARY KEY,
                        aggregate_id  UUID         NOT NULL,
                        version       INTEGER      NOT NULL,
                        event_type    VARCHAR(100) NOT NULL,
                        payload       JSONB        NOT NULL,
                        created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
                        published_at  TIMESTAMPTZ,
    -- (aggregate_id, version) identifies an event and lets consumers detect duplicates
                        CONSTRAINT uq_outbox_aggregate_version UNIQUE (aggregate_id, version)
);

CREATE INDEX idx_outbox_pending ON outbox (id) WHERE published_at IS NULL;