-- R03 / spec 10 §12: transactional outbox for reliable service-to-service calls.
-- submission_outbox (submission-service V17) is a different schema for RabbitMQ
-- processing jobs — this table follows the §12 contract exactly.
CREATE TABLE outbox_event (
    event_id uuid PRIMARY KEY,
    aggregate_id uuid NOT NULL,
    type varchar(80) NOT NULL,
    target_service varchar(30) NOT NULL,
    payload jsonb NOT NULL,
    idempotency_key varchar(200) NOT NULL UNIQUE,
    status varchar(10) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING','SENT','DEAD')),
    attempts int NOT NULL DEFAULT 0,
    next_attempt_at timestamptz NOT NULL,
    last_error text,
    created_at timestamptz NOT NULL DEFAULT now(),
    sent_at timestamptz
);
CREATE INDEX outbox_event_pending ON outbox_event(status, next_attempt_at);
