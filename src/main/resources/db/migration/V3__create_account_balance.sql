-- Read model: current balance of each account, kept up to date from the Kafka events.
CREATE TABLE account_balance (
                                 account_id        UUID          PRIMARY KEY,
                                 currency          VARCHAR(3)    NOT NULL,
                                 available_amount  NUMERIC(19,4) NOT NULL,
                                 reserved_amount   NUMERIC(19,4) NOT NULL,
    -- Version of the last event applied: lets the consumer skip duplicates and detect gaps
                                 last_version      INTEGER       NOT NULL CHECK (last_version > 0),
                                 updated_at        TIMESTAMPTZ   NOT NULL DEFAULT now()
);