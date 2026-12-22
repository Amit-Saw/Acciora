CREATE TABLE dispatch_jobs (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL,
    status VARCHAR(30) NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    next_attempt_at TIMESTAMPTZ,
    last_attempt_at TIMESTAMPTZ,
    last_failure_reason VARCHAR(100),
    lease_until TIMESTAMPTZ,
    lease_token UUID,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_dispatch_jobs_order UNIQUE (order_id),
    CONSTRAINT fk_dispatch_jobs_order FOREIGN KEY (order_id) REFERENCES orders (id)
);

CREATE INDEX idx_dispatch_jobs_status_next_attempt ON dispatch_jobs (status, next_attempt_at);
CREATE INDEX idx_dispatch_jobs_status_lease ON dispatch_jobs (status, lease_until);

CREATE TABLE rider_offers (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL,
    rider_id UUID NOT NULL,
    dispatch_job_id UUID NOT NULL,
    attempt_number INTEGER NOT NULL CHECK (attempt_number > 0),
    status VARCHAR(30) NOT NULL,
    distance_meters DOUBLE PRECISION NOT NULL CHECK (distance_meters >= 0),
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    responded_at TIMESTAMPTZ,
    CONSTRAINT fk_rider_offers_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_rider_offers_rider FOREIGN KEY (rider_id) REFERENCES riders (id),
    CONSTRAINT fk_rider_offers_dispatch_job FOREIGN KEY (dispatch_job_id) REFERENCES dispatch_jobs (id),
    CONSTRAINT uq_rider_offers_job_attempt UNIQUE (dispatch_job_id, attempt_number),
    CONSTRAINT ck_rider_offers_expiry CHECK (expires_at > created_at)
);

-- Sequential-offer strategy: at most one actionable offer per order.
CREATE UNIQUE INDEX uq_pending_offer_per_order ON rider_offers (order_id) WHERE status = 'PENDING';
CREATE INDEX idx_rider_offers_rider_status_expires ON rider_offers (rider_id, status, expires_at);
CREATE INDEX idx_rider_offers_order_created ON rider_offers (order_id, created_at);
CREATE INDEX idx_rider_offers_status_expires ON rider_offers (status, expires_at);

CREATE TABLE rider_assignments (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL,
    rider_id UUID NOT NULL,
    offer_id UUID NOT NULL,
    status VARCHAR(30) NOT NULL,
    assigned_at TIMESTAMPTZ NOT NULL,
    ended_at TIMESTAMPTZ,
    termination_reason VARCHAR(100),
    CONSTRAINT fk_rider_assignments_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_rider_assignments_rider FOREIGN KEY (rider_id) REFERENCES riders (id),
    CONSTRAINT fk_rider_assignments_offer FOREIGN KEY (offer_id) REFERENCES rider_offers (id),
    CONSTRAINT uq_rider_assignments_offer UNIQUE (offer_id)
);

-- Final database-level safeguard against double assignment.
CREATE UNIQUE INDEX uq_active_assignment_per_order ON rider_assignments (order_id) WHERE status = 'ACTIVE';
CREATE INDEX idx_rider_assignments_rider_status ON rider_assignments (rider_id, status);
