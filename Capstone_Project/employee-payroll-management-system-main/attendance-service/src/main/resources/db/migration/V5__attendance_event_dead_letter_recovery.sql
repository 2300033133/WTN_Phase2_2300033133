CREATE TABLE attendance_event_dead_letter_recovery (
    recovery_id VARCHAR(36) NOT NULL,
    dead_letter_id VARCHAR(36) NOT NULL,
    replay_attempt_id VARCHAR(36) NULL,
    request_id VARCHAR(36) NOT NULL,
    original_event_id VARCHAR(36) NULL,
    original_payload_sha256 VARCHAR(64) NULL,
    checked_event_id VARCHAR(36) NULL,
    checked_payload_sha256 VARCHAR(64) NULL,
    original_inbox_status VARCHAR(24) NULL,
    inbox_status VARCHAR(24) NULL,
    requested_by_user_id BIGINT NOT NULL,
    requested_by_username VARCHAR(120) NOT NULL,
    operator_reason VARCHAR(255) NOT NULL,
    requested_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    completed_at DATETIME(6) NULL,
    outcome VARCHAR(32) NOT NULL,
    failure_code VARCHAR(64) NULL,
    PRIMARY KEY (recovery_id),
    UNIQUE KEY uq_attendance_dead_letter_recovery_request (request_id),
    KEY idx_attendance_dead_letter_recovery_history (dead_letter_id, requested_at),
    CONSTRAINT fk_attendance_dead_letter_recovery_source
        FOREIGN KEY (dead_letter_id)
        REFERENCES attendance_event_dead_letter (dead_letter_id),
    CONSTRAINT fk_attendance_dead_letter_recovery_attempt
        FOREIGN KEY (replay_attempt_id)
        REFERENCES attendance_event_dead_letter_replay_attempt (replay_attempt_id)
) ENGINE=InnoDB;
