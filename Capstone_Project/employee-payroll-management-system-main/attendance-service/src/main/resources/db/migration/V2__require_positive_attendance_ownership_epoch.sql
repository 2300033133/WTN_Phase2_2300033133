ALTER TABLE attendance_ownership_epoch
    ADD CONSTRAINT chk_attendance_positive_epoch CHECK (active_epoch > 0);
