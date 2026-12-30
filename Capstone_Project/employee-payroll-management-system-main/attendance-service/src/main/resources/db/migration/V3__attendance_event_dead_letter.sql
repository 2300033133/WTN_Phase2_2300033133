CREATE TABLE attendance_event_dead_letter (
    dead_letter_id VARCHAR(36) NOT NULL,
    event_id VARCHAR(36) NULL,
    source_topic VARCHAR(249) NOT NULL,
    source_partition INT NOT NULL,
    source_offset BIGINT NOT NULL,
    payload_sha256 VARCHAR(64) NOT NULL,
    raw_payload LONGTEXT NOT NULL,
    failure_code VARCHAR(64) NOT NULL,
    failure_detail VARCHAR(255) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    resolved_at DATETIME(6) NULL,
    PRIMARY KEY (dead_letter_id),
    UNIQUE KEY uq_attendance_event_dead_letter_source
        (source_topic, source_partition, source_offset),
    KEY idx_attendance_event_dead_letter_status (status, created_at),
    KEY idx_attendance_event_dead_letter_event (event_id)
) ENGINE=InnoDB;
