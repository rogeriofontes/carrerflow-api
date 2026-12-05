CREATE TABLE outbox_events (
    id           UUID PRIMARY KEY,
    event_type   VARCHAR(50)  NOT NULL,
    aggregate_id UUID         NOT NULL,
    status       VARCHAR(20)  NOT NULL,
    attempts     INTEGER      NOT NULL DEFAULT 0,
    available_at TIMESTAMP    NOT NULL,
    locked_until TIMESTAMP,
    last_error   VARCHAR(500),
    created_at   TIMESTAMP    NOT NULL,
    processed_at TIMESTAMP
);

CREATE INDEX idx_outbox_events_due ON outbox_events (status, available_at);
CREATE INDEX idx_outbox_events_aggregate ON outbox_events (event_type, aggregate_id);

-- Evaluations still waiting for the AI move from the old retry job to the outbox.
INSERT INTO outbox_events (id, event_type, aggregate_id, status, attempts, available_at, created_at)
SELECT gen_random_uuid(), 'STAR_EVALUATION', submission_id, 'PENDING', 0, NOW(), NOW()
FROM star_evaluations
WHERE evaluation_status IN ('PENDING', 'FAILED');
