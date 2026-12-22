CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,
    aggregate_type VARCHAR(80) NOT NULL,
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(30) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    available_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ,
    lease_until TIMESTAMPTZ,
    lease_token UUID,
    last_error VARCHAR(500)
);

CREATE INDEX idx_outbox_status_available ON outbox_events (status, available_at);
CREATE INDEX idx_outbox_status_lease ON outbox_events (status, lease_until);
