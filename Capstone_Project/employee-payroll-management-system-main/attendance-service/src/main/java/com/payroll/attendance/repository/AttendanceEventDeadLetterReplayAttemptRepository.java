package com.payroll.attendance.repository;

import com.payroll.attendance.entity.AttendanceEventDeadLetterReplayAttempt;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AttendanceEventDeadLetterReplayAttemptRepository
        extends JpaRepository<AttendanceEventDeadLetterReplayAttempt, String> {

    Optional<AttendanceEventDeadLetterReplayAttempt> findByRequestId(String requestId);

    Optional<AttendanceEventDeadLetterReplayAttempt> findByApprovalRequestId(String approvalRequestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select attempt from AttendanceEventDeadLetterReplayAttempt attempt "
            + "where attempt.requestId = :requestId")
    Optional<AttendanceEventDeadLetterReplayAttempt> findForUpdateByRequestId(
            @Param("requestId") String requestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select attempt from AttendanceEventDeadLetterReplayAttempt attempt "
            + "where attempt.approvalRequestId = :approvalRequestId")
    Optional<AttendanceEventDeadLetterReplayAttempt> findForUpdateByApprovalRequestId(
            @Param("approvalRequestId") String approvalRequestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select attempt from AttendanceEventDeadLetterReplayAttempt attempt "
            + "where attempt.replayAttemptId = :replayAttemptId")
    Optional<AttendanceEventDeadLetterReplayAttempt> findForUpdate(
            @Param("replayAttemptId") String replayAttemptId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AttendanceEventDeadLetterReplayAttempt>
            findFirstByDeadLetterIdAndOutcomeOrderByRequestedAtDesc(
                    String deadLetterId,
                    String outcome);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AttendanceEventDeadLetterReplayAttempt> findFirstByDeadLetterIdOrderByRequestedAtDesc(
            String deadLetterId);
}
