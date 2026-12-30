package com.payroll.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "leave_attendance_replay_coordination")
public class LeaveAttendanceReplayCoordination {

    @Id
    @Column(name = "leave_id", nullable = false)
    private Long leaveId;

    @Column(name = "active_replay_attempt_id", length = 36)
    private String activeReplayAttemptId;

    @Column(name = "claimed_by_user_id")
    private Long claimedByUserId;

    @Column(name = "claimed_by_username", length = 120)
    private String claimedByUsername;

    @Column(name = "claimed_at")
    private LocalDateTime claimedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected LeaveAttendanceReplayCoordination() {
    }

    public static LeaveAttendanceReplayCoordination create(Long leaveId) {
        LeaveAttendanceReplayCoordination coordination = new LeaveAttendanceReplayCoordination();
        coordination.leaveId = leaveId;
        return coordination;
    }

    public Long getLeaveId() {
        return leaveId;
    }

    public String getActiveReplayAttemptId() {
        return activeReplayAttemptId;
    }

    public Long getClaimedByUserId() {
        return claimedByUserId;
    }

    public String getClaimedByUsername() {
        return claimedByUsername;
    }

    public LocalDateTime getClaimedAt() {
        return claimedAt;
    }

    public void claim(String replayAttemptId, Long userId, String username) {
        activeReplayAttemptId = replayAttemptId;
        claimedByUserId = userId;
        claimedByUsername = username;
        claimedAt = LocalDateTime.now();
    }

    public void release(String replayAttemptId) {
        if (replayAttemptId.equals(activeReplayAttemptId)) {
            activeReplayAttemptId = null;
            claimedByUserId = null;
            claimedByUsername = null;
            claimedAt = null;
        }
    }

    @PrePersist
    @PreUpdate
    void updateTimestamp() {
        updatedAt = LocalDateTime.now();
    }
}
