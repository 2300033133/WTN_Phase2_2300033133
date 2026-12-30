package com.payroll.service;

import com.payroll.entity.AttendanceOwnerMode;
import com.payroll.entity.AttendanceOwnershipEpoch;
import com.payroll.entity.LeaveAttendanceOutbox;
import com.payroll.messaging.ClaimedLeaveAttendanceEvent;
import com.payroll.repository.AttendanceOwnershipEpochRepository;
import com.payroll.repository.LeaveAttendanceOutboxRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaveAttendanceOutboxRelayService {

    private static final int BATCH_SIZE = 25;

    private final LeaveAttendanceOutboxRepository outboxRepository;
    private final AttendanceOwnershipEpochRepository ownershipRepository;

    @Transactional
    public List<ClaimedLeaveAttendanceEvent> claimDueEvents() {
        LocalDateTime now = LocalDateTime.now();
        return outboxRepository.lockDueEvents(now, PageRequest.of(0, BATCH_SIZE)).stream()
                .map(event -> {
                    event.setAttemptCount(event.getAttemptCount() + 1);
                    event.setClaimedUntil(now.plusMinutes(2));
                    return new ClaimedLeaveAttendanceEvent(
                            event.getEventId(),
                            event.getEmployeeId(),
                            event.getOwnershipEpoch(),
                            event.getAttemptCount(),
                            event.getPayload());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean isCurrentEpoch(long epoch) {
        AttendanceOwnershipEpoch current = ownershipRepository.findCurrentForRead()
                .orElseThrow(() -> new IllegalStateException("Attendance ownership state is not initialized"));
        return current.getOwnerMode() == AttendanceOwnerMode.ATTENDANCE_SERVICE
                && current.getActiveEpoch() == epoch;
    }

    @Transactional
    public void markPublished(String eventId) {
        LeaveAttendanceOutbox event = getEvent(eventId);
        event.setStatus("PUBLISHED");
        event.setPublishedAt(LocalDateTime.now());
        event.setClaimedUntil(null);
        event.setLastError(null);
    }

    @Transactional
    public void markHeld(String eventId, String reason) {
        LeaveAttendanceOutbox event = getEvent(eventId);
        event.setStatus("HELD");
        event.setClaimedUntil(null);
        event.setLastError(reason);
    }

    @Transactional
    public void markRetry(String eventId, int attemptCount, String safeError) {
        LeaveAttendanceOutbox event = getEvent(eventId);
        event.setStatus("RETRY_WAIT");
        event.setClaimedUntil(null);
        event.setLastError(safeError);
        long delaySeconds = Math.min(300L, 1L << Math.min(attemptCount, 8));
        event.setNextAttemptAt(LocalDateTime.now().plusSeconds(delaySeconds));
    }

    private LeaveAttendanceOutbox getEvent(String eventId) {
        return outboxRepository.findById(eventId)
                .orElseThrow(() -> new IllegalStateException("Claimed leave attendance event disappeared"));
    }
}
