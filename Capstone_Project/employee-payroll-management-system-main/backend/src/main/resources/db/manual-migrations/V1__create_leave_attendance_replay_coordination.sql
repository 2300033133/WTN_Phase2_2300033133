CREATE TABLE IF NOT EXISTS employee_payroll.leave_attendance_replay_coordination (
    leave_id BIGINT NOT NULL PRIMARY KEY,
    active_replay_attempt_id VARCHAR(36),
    claimed_by_user_id BIGINT,
    claimed_by_username VARCHAR(120),
    claimed_at DATETIME,
    updated_at DATETIME NOT NULL,
    CONSTRAINT fk_leave_replay_coordination_leave
        FOREIGN KEY (leave_id) REFERENCES employee_payroll.leave_requests(id)
) ENGINE=InnoDB;
