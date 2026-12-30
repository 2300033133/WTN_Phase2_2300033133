CREATE TABLE IF NOT EXISTS employee_change_outbox (
    event_id VARCHAR(36) NOT NULL PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    event_type VARCHAR(32) NOT NULL,
    payload TEXT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    published_at DATETIME(6) NULL,
    INDEX idx_employee_outbox_pending (published_at, created_at)
);
