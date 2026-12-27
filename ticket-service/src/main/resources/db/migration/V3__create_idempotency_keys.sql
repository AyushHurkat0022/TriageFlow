CREATE TABLE idempotency_keys (
    idempotency_key VARCHAR(128) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    ticket_id BIGINT NULL,
    response_status INT NOT NULL,
    response_body LONGTEXT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    PRIMARY KEY (idempotency_key),
    CONSTRAINT fk_idempotency_ticket FOREIGN KEY (ticket_id) REFERENCES tickets (id)
);

CREATE INDEX idx_idempotency_expires ON idempotency_keys (expires_at);