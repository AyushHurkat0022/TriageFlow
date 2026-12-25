CREATE TABLE IF NOT EXISTS tickets (
                                       id BIGINT NOT NULL AUTO_INCREMENT,
                                       title VARCHAR(100) NOT NULL,
    description TEXT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    customer_tier VARCHAR(20) NOT NULL,
    sla_due_at DATETIME(6) NULL,
    deleted BIT(1) NOT NULL DEFAULT b'0',
    deleted_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_tickets_deleted_status (deleted, status),
    INDEX idx_tickets_tier (customer_tier),
    INDEX idx_tickets_priority (priority)
    );