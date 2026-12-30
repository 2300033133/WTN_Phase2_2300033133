-- Backend manual migration 001. Must be manually reviewed and applied by an authorized operator.
-- This file is not an automatic Flyway migration.
CREATE TABLE IF NOT EXISTS employee_payroll.attendance_ownership_audit (
    id BIGINT NOT NULL AUTO_INCREMENT,
    operator_user_id BIGINT NOT NULL,
    operator_username VARCHAR(50) NOT NULL,
    previous_owner VARCHAR(32) NOT NULL,
    previous_epoch BIGINT NOT NULL,
    new_owner VARCHAR(32) NOT NULL,
    new_epoch BIGINT NOT NULL,
    transitioned_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_attendance_ownership_audit_transitioned_at (transitioned_at)
) ENGINE=InnoDB;
