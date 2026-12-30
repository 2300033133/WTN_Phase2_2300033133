CREATE TABLE leave_attendance_outbox (
    event_id VARCHAR(36) NOT NULL,
    leave_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    schema_version SMALLINT NOT NULL,
    ownership_epoch BIGINT NOT NULL,
    payload JSON NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    claimed_until DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    published_at DATETIME(6) NULL,
    last_error TEXT NULL,
    PRIMARY KEY (event_id),
    UNIQUE KEY uq_leave_attendance_approval (leave_id, event_type, schema_version),
    KEY idx_leave_attendance_outbox_due (status, next_attempt_at, created_at)
) ENGINE=InnoDB;

CREATE TABLE attendance_event_inbox (
    event_id VARCHAR(36) NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    schema_version SMALLINT NOT NULL,
    ownership_epoch BIGINT NOT NULL,
    payload_sha256 CHAR(64) NOT NULL,
    status VARCHAR(24) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    received_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at DATETIME(6) NULL,
    last_error TEXT NULL,
    PRIMARY KEY (event_id),
    KEY idx_attendance_event_inbox_status (status, updated_at)
) ENGINE=InnoDB;

CREATE TABLE attendance_ownership_epoch (
    singleton_id TINYINT UNSIGNED NOT NULL,
    owner_mode VARCHAR(32) NOT NULL,
    active_epoch BIGINT NOT NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (singleton_id),
    CONSTRAINT chk_attendance_ownership_singleton CHECK (singleton_id = 1),
    CONSTRAINT chk_attendance_owner_mode CHECK (owner_mode IN ('LEGACY', 'ATTENDANCE_SERVICE'))
) ENGINE=InnoDB;

INSERT INTO attendance_ownership_epoch (singleton_id, owner_mode, active_epoch)
VALUES (1, 'LEGACY', 1);
