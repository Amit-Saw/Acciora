CREATE TABLE idempotency_keys (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL,
    operation VARCHAR(80) NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    order_id UUID,
    response_status INTEGER,
    response_body TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_idempotency_customer FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_idempotency_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT uq_idempotency_scope UNIQUE (customer_id, operation, idempotency_key)
);
