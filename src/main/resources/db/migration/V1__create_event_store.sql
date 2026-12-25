-- Append-only event store: one row per domain event, ordered per account by version.
CREATE TABLE event_store (
                             id            BIGSERIAL    PRIMARY KEY,
                             aggregate_id  UUID         NOT NULL,
                             version       INTEGER      NOT NULL CHECK (version > 0),
                             event_type    VARCHAR(100) NOT NULL,
                             payload       JSONB        NOT NULL,
                             occurred_at   TIMESTAMPTZ  NOT NULL,
                             recorded_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- Optimistic concurrency: two writers cannot persist the same version of an account
                             CONSTRAINT uq_event_store_aggregate_version UNIQUE (aggregate_id, version)
);

-- Events are facts: they can never be changed or deleted once written.
CREATE FUNCTION forbid_event_store_changes() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'event_store is append-only';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER event_store_append_only
    BEFORE UPDATE OR DELETE ON event_store
    FOR EACH ROW EXECUTE FUNCTION forbid_event_store_changes();