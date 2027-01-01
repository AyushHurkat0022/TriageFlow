ALTER TABLE tickets ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
CREATE TABLE ticket_audit_logs
(
    id BIGINT NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    old_status VARCHAR(32) NULL,
    new_status VARCHAR(32) NULL,
    actor VARCHAR(120) NOT NULL DEFAULT 'system',
    metadata_json VARCHAR(1000) NULL,
    occurred_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_ticket FOREIGN KEY (ticket_id) REFERENCES tickets (id)
);

CREATE INDEX idx_audit_ticket_occurred ON ticket_audit_logs (ticket_id, occurred_at);