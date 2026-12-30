package com.payroll.attendance.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.attendance.dto.DeadLetterReplayRequest;
import com.payroll.attendance.dto.DeadLetterRecoveryRequest;
import com.payroll.attendance.dto.DeadLetterSuccessorApprovalRequest;
import com.payroll.attendance.dto.DeadLetterSuccessorRequest;
import com.payroll.attendance.entity.AttendanceEventDeadLetter;
import com.payroll.attendance.entity.AttendanceEventDeadLetterRecovery;
import com.payroll.attendance.entity.AttendanceEventDeadLetterReplayAttempt;
import com.payroll.attendance.entity.AttendanceEventInbox;
import com.payroll.attendance.messaging.KafkaRecordPosition;
import com.payroll.attendance.messaging.LeaveApprovedEvent;
import com.payroll.attendance.messaging.LeaveEventProcessingResult;
import com.payroll.attendance.messaging.PayloadSha256;
import com.payroll.attendance.repository.AttendanceEventDeadLetterReplayAttemptRepository;
import com.payroll.attendance.repository.AttendanceEventDeadLetterRecoveryRepository;
import com.payroll.attendance.repository.AttendanceEventDeadLetterRepository;
import com.payroll.attendance.repository.AttendanceEventInboxRepository;
import com.payroll.attendance.security.AttendancePrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class AttendanceEventDeadLetterReplayStateService {

    private static final String ATTENDANCE_SERVICE_MODE = "ATTENDANCE_SERVICE";
    private static final String REJECTED = "REJECTED";
    private static final String BLOCKED_NOT_OWNER = "BLOCKED_NOT_OWNER";
    private static final String BLOCKED_STALE_EPOCH = "BLOCKED_STALE_EPOCH";
    private static final String BLOCKED_OWNERSHIP = "BLOCKED_OWNERSHIP";
    private static final String CONFLICT = "CONFLICT";
    private static final String DUPLICATE = "DUPLICATE";

    private final AttendanceEventDeadLetterRepository deadLetterRepository;
    private final AttendanceEventDeadLetterReplayAttemptRepository attemptRepository;
    private final AttendanceEventDeadLetterRecoveryRepository recoveryRepository;
    private final AttendanceEventInboxRepository inboxRepository;
    private final AttendanceOwnershipService ownershipService;
    private final ObjectMapper objectMapper;
    private final String topic;

    public AttendanceEventDeadLetterReplayStateService(
            AttendanceEventDeadLetterRepository deadLetterRepository,
            AttendanceEventDeadLetterReplayAttemptRepository attemptRepository,
            AttendanceEventDeadLetterRecoveryRepository recoveryRepository,
            AttendanceEventInboxRepository inboxRepository,
            AttendanceOwnershipService ownershipService,
            ObjectMapper objectMapper,
            @Value("${app.attendance.leave-event-topic:leave.approved.v1}") String topic) {
        this.deadLetterRepository = deadLetterRepository;
        this.attemptRepository = attemptRepository;
        this.recoveryRepository = recoveryRepository;
        this.inboxRepository = inboxRepository;
        this.ownershipService = ownershipService;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    @Transactional(readOnly = true)
    public Page<AttendanceEventDeadLetter> findOpen(Pageable pageable) {
        return deadLetterRepository.findByStatusOrderByCreatedAtAsc(
                AttendanceEventDeadLetter.OPEN, pageable);
    }

    @Transactional(readOnly = true)
    public AttendanceEventDeadLetter getDeadLetter(String deadLetterId) {
        return deadLetterRepository.findById(deadLetterId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Dead-letter record not found"));
    }

    @Transactional(readOnly = true)
    public AttendanceEventDeadLetterReplayAttempt getReplayAttempt(String replayAttemptId) {
        return attemptRepository.findById(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
    }

    @Transactional(readOnly = true)
    public AttendanceEventDeadLetterRecovery getRecovery(String recoveryId) {
        return recoveryRepository.findById(recoveryId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Recovery record not found"));
    }

    @Transactional(readOnly = true)
    public Long pendingSuccessorLeaveId(String replayAttemptId) {
        AttendanceEventDeadLetterReplayAttempt attempt = attemptRepository.findById(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        if (!AttendanceEventDeadLetterReplayAttempt.SUCCESSOR.equals(attempt.getReplayKind())
                || !AttendanceEventDeadLetterReplayAttempt.PENDING_APPROVAL.equals(attempt.getOutcome())) {
            throw new com.payroll.attendance.exception.BadRequestException(
                    "Successor is not awaiting approval");
        }
        LeaveApprovedEvent event = parse(attempt.getReplayPayload());
        if (!isValid(event)) {
            throw new com.payroll.attendance.exception.BadRequestException(
                    "Successor event is invalid");
        }
        return event.leaveId();
    }

    @Transactional
    public void assertReplayAttemptCanProcess(
            String replayAttemptId,
            LeaveApprovedEvent event,
            String rawPayload) {
        AttendanceEventDeadLetterReplayAttempt observed = attemptRepository.findById(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        AttendanceEventDeadLetter deadLetter = lockDeadLetter(observed.getDeadLetterId());
        AttendanceEventDeadLetterReplayAttempt attempt = attemptRepository.findForUpdate(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        String payloadSha256 = PayloadSha256.of(rawPayload);
        boolean exactReplay = AttendanceEventDeadLetterReplayAttempt.REPLAY.equals(attempt.getReplayKind())
                && attempt.getReplayPayload() == null
                && Objects.equals(event.eventId(), attempt.getOriginalEventId())
                && Objects.equals(payloadSha256, attempt.getOriginalPayloadSha256())
                && Objects.equals(rawPayload, deadLetter.getRawPayload());
        boolean successor = AttendanceEventDeadLetterReplayAttempt.SUCCESSOR.equals(attempt.getReplayKind())
                && Objects.equals(event.eventId(), attempt.getReplayEventId())
                && Objects.equals(payloadSha256, attempt.getReplayPayloadSha256())
                && Objects.equals(rawPayload, attempt.getReplayPayload());
        if (!AttendanceEventDeadLetterReplayAttempt.IN_PROGRESS.equals(attempt.getOutcome())
                || !AttendanceEventDeadLetter.REPLAYING.equals(deadLetter.getStatus())
                || !Objects.equals(attempt.getOriginalEventId(), deadLetter.getEventId())
                || !Objects.equals(attempt.getOriginalPayloadSha256(), deadLetter.getPayloadSha256())
                || !exactReplay && !successor) {
            throw new com.payroll.attendance.exception.BadRequestException(
                    "Replay attempt is no longer active or its source changed");
        }
    }

    @Transactional
    public AttendanceEventDeadLetterReplayAttempt finishCoordinationFailure(
            String replayAttemptId,
            String outcome,
            String failureCode) {
        AttendanceEventDeadLetterReplayAttempt observed = attemptRepository.findById(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        AttendanceEventDeadLetter deadLetter = lockDeadLetter(observed.getDeadLetterId());
        AttendanceEventDeadLetterReplayAttempt attempt = attemptRepository.findForUpdate(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        deadLetter.markOpen();
        deadLetterRepository.save(deadLetter);
        attempt.complete(outcome, failureCode);
        return attemptRepository.save(attempt);
    }

    @Transactional
    public void markCoordinationReleasePending(String replayAttemptId) {
        AttendanceEventDeadLetterReplayAttempt observed = attemptRepository.findById(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        lockDeadLetter(observed.getDeadLetterId());
        AttendanceEventDeadLetterReplayAttempt attempt = attemptRepository.findForUpdate(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        attempt.markCoordinationReleasePending();
        attemptRepository.save(attempt);
    }

    @Transactional
    public void clearCoordinationReleasePending(String replayAttemptId) {
        AttendanceEventDeadLetterReplayAttempt observed = attemptRepository.findById(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        lockDeadLetter(observed.getDeadLetterId());
        AttendanceEventDeadLetterReplayAttempt attempt = attemptRepository.findForUpdate(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        if ("COORDINATION_RELEASE_PENDING".equals(attempt.getFailureCode())) {
            attempt.clearFailureCode();
            attemptRepository.save(attempt);
        }
    }

    @Transactional
    public AttendanceEventDeadLetterRecovery recover(
            String deadLetterId,
            DeadLetterRecoveryRequest request,
            AttendancePrincipal operator) {
        AttendanceEventDeadLetter deadLetter = lockDeadLetter(deadLetterId);
        Optional<AttendanceEventDeadLetterRecovery> existingRecovery =
                recoveryRepository.findForUpdateByRequestId(request.requestId());
        if (existingRecovery.isPresent()) {
            if (!existingRecovery.get().getDeadLetterId().equals(deadLetterId)) {
                throw new com.payroll.attendance.exception.BadRequestException(
                        "Recovery request ID has already been used for another dead-letter record");
            }
            return existingRecovery.get();
        }

        Optional<AttendanceEventDeadLetterReplayAttempt> inProgress =
                attemptRepository.findFirstByDeadLetterIdAndOutcomeOrderByRequestedAtDesc(
                        deadLetterId, AttendanceEventDeadLetterReplayAttempt.IN_PROGRESS);
        AttendanceEventDeadLetterReplayAttempt attempt = inProgress.orElse(null);
        AttendanceEventDeadLetterRecovery recovery =
                AttendanceEventDeadLetterRecovery.create(
                        deadLetter, attempt, request.requestId(), operator, request.reason());

        if (!request.expectedPayloadSha256().equalsIgnoreCase(deadLetter.getPayloadSha256())) {
            return completeRecovery(recovery, "REJECTED_SOURCE_HASH_MISMATCH", "SOURCE_HASH_MISMATCH");
        }
        if (!AttendanceEventDeadLetter.REPLAYING.equals(deadLetter.getStatus())) {
            return completeRecovery(recovery, "NOT_REPLAYING", "DEAD_LETTER_NOT_REPLAYING");
        }
        if (attempt == null) {
            return completeRecovery(recovery, "NO_IN_PROGRESS_ATTEMPT", "NO_IN_PROGRESS_ATTEMPT");
        }
        if (!Objects.equals(attempt.getOriginalEventId(), deadLetter.getEventId())
                || !Objects.equals(attempt.getOriginalPayloadSha256(), deadLetter.getPayloadSha256())
                || !isValidInProgressAttempt(attempt)
                || !PayloadSha256.of(deadLetter.getRawPayload()).equals(deadLetter.getPayloadSha256())) {
            return completeRecovery(recovery, "BLOCKED_SOURCE_MISMATCH", "SOURCE_RECORD_CHANGED");
        }

        Optional<AttendanceEventInbox> originalInbox =
                inboxRepository.findById(deadLetter.getEventId());
        recovery.recordOriginalInboxStatus(
                originalInbox.map(AttendanceEventInbox::getStatus).orElse(null));
        if (originalInbox.isPresent()
                && !deadLetter.getPayloadSha256().equals(originalInbox.get().getPayloadSha256())) {
            return completeRecovery(recovery, "BLOCKED_INBOX_CONFLICT", "ORIGINAL_INBOX_HASH_MISMATCH");
        }

        if (originalInbox.isPresent()
                && AttendanceEventInbox.PROCESSED.equals(originalInbox.get().getStatus())) {
            attempt.complete("RECOVERED_ORIGINAL_PROCESSED", null);
            deadLetter.markResolved(LocalDateTime.now());
            deadLetterRepository.save(deadLetter);
            recovery.recordInboxCheck(
                    deadLetter.getEventId(),
                    deadLetter.getPayloadSha256(),
                    originalInbox.get().getStatus());
            return completeRecovery(recovery, "RECOVERED_PROCESSED", null);
        }

        String processingEventId = deadLetter.getEventId();
        String processingPayloadSha256 = deadLetter.getPayloadSha256();
        if (AttendanceEventDeadLetterReplayAttempt.SUCCESSOR.equals(attempt.getReplayKind())) {
            processingEventId = attempt.getReplayEventId();
            processingPayloadSha256 = attempt.getReplayPayloadSha256();
        } else if (!AttendanceEventDeadLetterReplayAttempt.REPLAY.equals(attempt.getReplayKind())) {
            return completeRecovery(recovery, "BLOCKED_ATTEMPT_KIND", "UNSUPPORTED_REPLAY_KIND");
        }
        if (processingEventId == null || processingPayloadSha256 == null) {
            return completeRecovery(recovery, "BLOCKED_ATTEMPT_DATA", "MISSING_PROCESSING_IDENTITY");
        }

        Optional<AttendanceEventInbox> processingInbox = processingEventId.equals(deadLetter.getEventId())
                ? originalInbox
                : inboxRepository.findById(processingEventId);
        recovery.recordInboxCheck(
                processingEventId,
                processingPayloadSha256,
                processingInbox.map(AttendanceEventInbox::getStatus).orElse(null));
        if (processingInbox.isPresent()
                && !processingPayloadSha256.equals(processingInbox.get().getPayloadSha256())) {
            return completeRecovery(recovery, "BLOCKED_INBOX_CONFLICT", "PROCESSING_INBOX_HASH_MISMATCH");
        }

        if (processingInbox.isPresent()
                && AttendanceEventInbox.PROCESSED.equals(processingInbox.get().getStatus())) {
            attempt.complete(
                    AttendanceEventDeadLetterReplayAttempt.SUCCESSOR.equals(attempt.getReplayKind())
                            ? "RECOVERED_SUCCESSOR_PROCESSED"
                            : "RECOVERED_PROCESSED",
                    null);
            if (AttendanceEventDeadLetterReplayAttempt.SUCCESSOR.equals(attempt.getReplayKind())) {
                deadLetter.markSuperseded(LocalDateTime.now());
            } else {
                deadLetter.markResolved(LocalDateTime.now());
            }
            recovery.complete(
                    AttendanceEventDeadLetterReplayAttempt.SUCCESSOR.equals(attempt.getReplayKind())
                            ? "RECOVERED_SUCCESSOR_PROCESSED"
                            : "RECOVERED_PROCESSED",
                    null);
            deadLetterRepository.save(deadLetter);
            attemptRepository.save(attempt);
            return recoveryRepository.save(recovery);
        }

        attempt.complete("RECOVERY_RELEASED", "PROCESSING_NOT_COMMITTED");
        deadLetter.markOpen();
        deadLetterRepository.save(deadLetter);
        attemptRepository.save(attempt);
        return completeRecovery(recovery, "RELEASED_FOR_RETRY", null);
    }

    @Transactional(readOnly = true)
    public Long getOriginalLeaveIdForRecovery(String deadLetterId) {
        AttendanceEventDeadLetter deadLetter = deadLetterRepository.findById(deadLetterId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Dead-letter record not found"));
        ParsedOriginal parsed = parseOriginal(deadLetter);
        if (!parsed.valid()) {
            throw new com.payroll.attendance.exception.BadRequestException(
                    "Dead-letter source event cannot be verified");
        }
        return parsed.event().leaveId();
    }

    @Transactional
    public boolean canReleaseCoordinationClaim(String deadLetterId, String replayAttemptId) {
        AttendanceEventDeadLetter deadLetter = lockDeadLetter(deadLetterId);
        AttendanceEventDeadLetterReplayAttempt attempt = attemptRepository.findForUpdate(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        return deadLetterId.equals(attempt.getDeadLetterId())
                && !AttendanceEventDeadLetterReplayAttempt.IN_PROGRESS.equals(attempt.getOutcome());
    }

    @Transactional
    public void recordRecoveryCoordinationAttempt(String recoveryId, String replayAttemptId) {
        AttendanceEventDeadLetterRecovery recovery = recoveryRepository.findForUpdateByRecoveryId(recoveryId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Recovery record not found"));
        AttendanceEventDeadLetterReplayAttempt attempt = attemptRepository.findById(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        if (!recovery.getDeadLetterId().equals(attempt.getDeadLetterId())) {
            throw new com.payroll.attendance.exception.BadRequestException(
                    "Coordination claim does not belong to this dead-letter record");
        }
        recovery.setReplayAttemptId(replayAttemptId);
        recoveryRepository.save(recovery);
    }

    @Transactional
    public void markRecoveryCoordinationFailure(String recoveryId, String failureCode) {
        AttendanceEventDeadLetterRecovery recovery = recoveryRepository.findForUpdateByRecoveryId(recoveryId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Recovery record not found"));
        recovery.markCoordinationReleasePending(failureCode);
        recoveryRepository.save(recovery);
    }

    @Transactional
    public void clearRecoveryCoordinationFailure(String recoveryId) {
        AttendanceEventDeadLetterRecovery recovery = recoveryRepository.findForUpdateByRecoveryId(recoveryId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Recovery record not found"));
        if ("COORDINATION_RELEASE_PENDING".equals(recovery.getFailureCode())
                || "COORDINATION_STILL_ACTIVE".equals(recovery.getFailureCode())) {
            recovery.clearFailureCode();
            recoveryRepository.save(recovery);
        }
    }

    private AttendanceEventDeadLetterRecovery completeRecovery(
            AttendanceEventDeadLetterRecovery recovery,
            String outcome,
            String failureCode) {
        recovery.complete(outcome, failureCode);
        return recoveryRepository.saveAndFlush(recovery);
    }

    private boolean isValidInProgressAttempt(AttendanceEventDeadLetterReplayAttempt attempt) {
        if (AttendanceEventDeadLetterReplayAttempt.REPLAY.equals(attempt.getReplayKind())) {
            return attempt.getReplayPayload() == null
                    && Objects.equals(attempt.getReplayEventId(), attempt.getOriginalEventId())
                    && Objects.equals(
                    attempt.getReplayPayloadSha256(), attempt.getOriginalPayloadSha256());
        }
        return AttendanceEventDeadLetterReplayAttempt.SUCCESSOR.equals(attempt.getReplayKind())
                && attempt.getReplayPayload() != null
                && attempt.getReplayEventId() != null
                && attempt.getReplayPayloadSha256() != null
                && PayloadSha256.of(attempt.getReplayPayload()).equals(attempt.getReplayPayloadSha256());
    }

    @Transactional
    public ReplayClaim claimReplay(
            String deadLetterId,
            DeadLetterReplayRequest request,
            AttendancePrincipal principal) {
        Optional<AttendanceEventDeadLetterReplayAttempt> existing =
                attemptRepository.findByRequestId(request.requestId());
        if (existing.isPresent()) {
            return existingRequest(existing.get(), deadLetterId);
        }
        AttendanceEventDeadLetter deadLetter = lockDeadLetter(deadLetterId);
        existing = attemptRepository.findByRequestId(request.requestId());
        if (existing.isPresent()) {
            return existingRequest(existing.get(), deadLetterId);
        }
        if (!AttendanceEventDeadLetter.OPEN.equals(deadLetter.getStatus())) {
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.REPLAY,
                    deadLetter.getEventId(), null, principal, request.reason(),
                    "NOT_OPEN", "DEAD_LETTER_NOT_OPEN");
        }
        if (!request.expectedPayloadSha256().equalsIgnoreCase(deadLetter.getPayloadSha256())) {
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.REPLAY,
                    deadLetter.getEventId(), null, principal, request.reason(),
                    REJECTED, "PAYLOAD_HASH_MISMATCH");
        }

        ParsedOriginal parsed = parseOriginal(deadLetter);
        if (!parsed.valid()) {
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.REPLAY,
                    deadLetter.getEventId(), null, principal, request.reason(),
                    REJECTED, parsed.failureCode());
        }

        String ownershipFailure = ownershipFailure(parsed.event().ownershipEpoch());
        if (ownershipFailure != null) {
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.REPLAY,
                    parsed.event().eventId(), null, principal, request.reason(),
                    ownershipFailure, ownershipFailure);
        }

        Optional<AttendanceEventInbox> existingInbox = inboxRepository.findById(parsed.event().eventId());
        if (existingInbox.isPresent()
                && !existingInbox.get().getPayloadSha256().equals(parsed.payloadSha256())) {
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.REPLAY,
                    parsed.event().eventId(), null, principal, request.reason(),
                    CONFLICT, "EVENT_ID_PAYLOAD_CONFLICT");
        }
        if (existingInbox.isPresent()
                && AttendanceEventInbox.PROCESSED.equals(existingInbox.get().getStatus())) {
            deadLetter.markResolved(LocalDateTime.now());
            deadLetterRepository.save(deadLetter);
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.REPLAY,
                    parsed.event().eventId(), null, principal, request.reason(),
                    DUPLICATE, null);
        }

        deadLetter.markReplaying();
        deadLetterRepository.save(deadLetter);
        AttendanceEventDeadLetterReplayAttempt attempt = createAttempt(
                deadLetter,
                request.requestId(),
                AttendanceEventDeadLetterReplayAttempt.REPLAY,
                parsed.event().eventId(),
                parsed.payloadSha256(),
                null,
                principal,
                request.reason(),
                AttendanceEventDeadLetterReplayAttempt.IN_PROGRESS);
        attemptRepository.saveAndFlush(attempt);
        return new ReplayClaim(
                true,
                attempt.getReplayAttemptId(),
                parsed.event(),
                deadLetter.getRawPayload(),
                position(deadLetter));
    }

    @Transactional
    public ReplayClaim proposeSuccessor(
            String deadLetterId,
            DeadLetterSuccessorRequest request,
            AttendancePrincipal principal) {
        Optional<AttendanceEventDeadLetterReplayAttempt> existing =
                attemptRepository.findByRequestId(request.requestId());
        if (existing.isPresent()) {
            return existingRequest(existing.get(), deadLetterId);
        }
        AttendanceEventDeadLetter deadLetter = lockDeadLetter(deadLetterId);
        existing = attemptRepository.findByRequestId(request.requestId());
        if (existing.isPresent()) {
            return existingRequest(existing.get(), deadLetterId);
        }
        if (!AttendanceEventDeadLetter.OPEN.equals(deadLetter.getStatus())) {
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.SUCCESSOR,
                    deadLetter.getEventId(), null, principal, request.reason(),
                    "NOT_OPEN", "DEAD_LETTER_NOT_OPEN");
        }
        if (!request.expectedPayloadSha256().equalsIgnoreCase(deadLetter.getPayloadSha256())) {
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.SUCCESSOR,
                    deadLetter.getEventId(), null, principal, request.reason(),
                    REJECTED, "PAYLOAD_HASH_MISMATCH");
        }

        ParsedOriginal parsed = parseOriginal(deadLetter);
        if (!parsed.valid()) {
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.SUCCESSOR,
                    deadLetter.getEventId(), null, principal, request.reason(),
                    REJECTED, parsed.failureCode());
        }

        AttendanceOwnershipService.OwnershipSnapshot ownership =
                ownershipService.readOwnershipSnapshot().orElse(null);
        String ownershipFailure = successorOwnershipFailure(ownership, parsed.event());
        if (ownershipFailure != null) {
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.SUCCESSOR,
                    parsed.event().eventId(), null, principal, request.reason(),
                    ownershipFailure, ownershipFailure);
        }

        Optional<AttendanceEventInbox> existingInbox = inboxRepository.findById(parsed.event().eventId());
        if (existingInbox.isPresent()
                && !existingInbox.get().getPayloadSha256().equals(parsed.payloadSha256())) {
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.SUCCESSOR,
                    parsed.event().eventId(), null, principal, request.reason(),
                    CONFLICT, "EVENT_ID_PAYLOAD_CONFLICT");
        }
        if (existingInbox.isPresent()
                && AttendanceEventInbox.PROCESSED.equals(existingInbox.get().getStatus())) {
            deadLetter.markResolved(LocalDateTime.now());
            deadLetterRepository.save(deadLetter);
            return immediateAttempt(
                    deadLetter, request.requestId(), AttendanceEventDeadLetterReplayAttempt.SUCCESSOR,
                    parsed.event().eventId(), null, principal, request.reason(),
                    DUPLICATE, null);
        }

        LeaveApprovedEvent successor = new LeaveApprovedEvent(
                parsed.event().schemaVersion(),
                UUID.randomUUID().toString(),
                parsed.event().eventType(),
                ownership.activeEpoch(),
                parsed.event().leaveId(),
                parsed.event().employeeId(),
                parsed.event().startDate(),
                parsed.event().endDate(),
                parsed.event().approvedAt());
        String successorPayload = serialize(successor);
        String successorHash = PayloadSha256.of(successorPayload);

        deadLetter.markReplaying();
        deadLetterRepository.save(deadLetter);
        AttendanceEventDeadLetterReplayAttempt attempt = createAttempt(
                deadLetter,
                request.requestId(),
                AttendanceEventDeadLetterReplayAttempt.SUCCESSOR,
                successor.eventId(),
                successorHash,
                successorPayload,
                principal,
                request.reason(),
                AttendanceEventDeadLetterReplayAttempt.PENDING_APPROVAL);
        attemptRepository.saveAndFlush(attempt);
        return new ReplayClaim(false, attempt.getReplayAttemptId(), successor, successorPayload, position(deadLetter));
    }

    @Transactional
    public ReplayClaim claimSuccessorApproval(
            String replayAttemptId,
            DeadLetterSuccessorApprovalRequest request,
            AttendancePrincipal approver) {
        AttendanceEventDeadLetterReplayAttempt observed = attemptRepository.findById(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        AttendanceEventDeadLetter deadLetter = lockDeadLetter(observed.getDeadLetterId());
        AttendanceEventDeadLetterReplayAttempt attempt = attemptRepository.findForUpdate(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        Optional<AttendanceEventDeadLetterReplayAttempt> existingApproval =
                attemptRepository.findForUpdateByApprovalRequestId(request.approvalRequestId());
        if (existingApproval.isPresent()) {
            if (!existingApproval.get().getReplayAttemptId().equals(replayAttemptId)) {
                throw new com.payroll.attendance.exception.BadRequestException(
                        "Approval request ID has already been used");
            }
            return new ReplayClaim(false, replayAttemptId, null, null, null);
        }
        if (!AttendanceEventDeadLetterReplayAttempt.SUCCESSOR.equals(attempt.getReplayKind())
                || !AttendanceEventDeadLetterReplayAttempt.PENDING_APPROVAL.equals(attempt.getOutcome())) {
            return new ReplayClaim(false, replayAttemptId, null, null, null);
        }
        if (attempt.getRequestedByUserId().equals(approver.userId())) {
            deadLetter.markOpen();
            attempt.rejectApproval(
                    request.approvalRequestId(),
                    principalSnapshot(approver),
                    request.reason(),
                    "REJECTED_SELF_APPROVAL",
                    "TWO_PERSON_APPROVAL_REQUIRED");
            return new ReplayClaim(false, replayAttemptId, null, null, null);
        }
        if (!AttendanceEventDeadLetter.REPLAYING.equals(deadLetter.getStatus())
                || !deadLetter.getPayloadSha256().equals(attempt.getOriginalPayloadSha256())) {
            deadLetter.markOpen();
            attempt.rejectApproval(
                    request.approvalRequestId(),
                    principalSnapshot(approver),
                    request.reason(),
                    REJECTED,
                    "SOURCE_RECORD_CHANGED");
            return new ReplayClaim(false, replayAttemptId, null, null, null);
        }

        LeaveApprovedEvent original = parseOriginal(deadLetter).event();
        LeaveApprovedEvent successor = parse(attempt.getReplayPayload());
        if (original == null || successor == null || !matchesSuccessor(original, successor)
                || !PayloadSha256.of(attempt.getReplayPayload()).equals(attempt.getReplayPayloadSha256())) {
            deadLetter.markOpen();
            attempt.rejectApproval(
                    request.approvalRequestId(),
                    principalSnapshot(approver),
                    request.reason(),
                    REJECTED,
                    "SUCCESSOR_PAYLOAD_INVALID");
            return new ReplayClaim(false, replayAttemptId, null, null, null);
        }
        AttendanceOwnershipService.OwnershipSnapshot ownership =
                ownershipService.readOwnershipSnapshot().orElse(null);
        String ownershipFailure = successorOwnershipFailure(ownership, original);
        if (ownershipFailure != null
                || ownership == null
                || successor.ownershipEpoch() != ownership.activeEpoch()) {
            deadLetter.markOpen();
            String failure = ownershipFailure == null ? "BLOCKED_STALE_EPOCH" : ownershipFailure;
            attempt.rejectApproval(
                    request.approvalRequestId(),
                    principalSnapshot(approver),
                    request.reason(),
                    failure,
                    failure);
            return new ReplayClaim(false, replayAttemptId, null, null, null);
        }

        attempt.markApproved(
                request.approvalRequestId(),
                principalSnapshot(approver),
                request.reason());
        return new ReplayClaim(
                true,
                replayAttemptId,
                successor,
                attempt.getReplayPayload(),
                position(deadLetter));
    }

    @Transactional
    public AttendanceEventDeadLetterReplayAttempt finish(
            String replayAttemptId,
            LeaveEventProcessingResult result,
            String failureCode) {
        AttendanceEventDeadLetterReplayAttempt observed = attemptRepository.findById(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        AttendanceEventDeadLetter deadLetter = lockDeadLetter(observed.getDeadLetterId());
        AttendanceEventDeadLetterReplayAttempt attempt = attemptRepository.findForUpdate(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        String outcome = result.name();
        if (result == LeaveEventProcessingResult.PROCESSED
                || result == LeaveEventProcessingResult.DUPLICATE) {
            if (AttendanceEventDeadLetterReplayAttempt.SUCCESSOR.equals(attempt.getReplayKind())) {
                deadLetter.markSuperseded(LocalDateTime.now());
                outcome = "SUCCESSOR_PROCESSED";
            } else {
                deadLetter.markResolved(LocalDateTime.now());
                outcome = result == LeaveEventProcessingResult.DUPLICATE ? DUPLICATE : "PROCESSED";
            }
        } else {
            deadLetter.markOpen();
        }
        deadLetterRepository.save(deadLetter);
        attempt.complete(outcome, failureCode);
        return attemptRepository.save(attempt);
    }

    @Transactional
    public AttendanceEventDeadLetterReplayAttempt finishFailure(
            String replayAttemptId,
            String failureCode) {
        AttendanceEventDeadLetterReplayAttempt observed = attemptRepository.findById(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        AttendanceEventDeadLetter deadLetter = lockDeadLetter(observed.getDeadLetterId());
        AttendanceEventDeadLetterReplayAttempt attempt = attemptRepository.findForUpdate(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
        deadLetter.markOpen();
        deadLetterRepository.save(deadLetter);
        attempt.complete("PROCESSING_FAILED", failureCode);
        return attemptRepository.save(attempt);
    }

    private ReplayClaim existingRequest(
            AttendanceEventDeadLetterReplayAttempt attempt,
            String deadLetterId) {
        if (!attempt.getDeadLetterId().equals(deadLetterId)) {
            throw new com.payroll.attendance.exception.BadRequestException(
                    "Request ID has already been used for another dead-letter record");
        }
        return new ReplayClaim(false, attempt.getReplayAttemptId(), null, null, null);
    }

    private ReplayClaim immediateAttempt(
            AttendanceEventDeadLetter deadLetter,
            String requestId,
            String replayKind,
            String replayEventId,
            String replayPayload,
            AttendancePrincipal principal,
            String reason,
            String outcome,
            String failureCode) {
        AttendanceEventDeadLetterReplayAttempt attempt = createAttempt(
                deadLetter,
                requestId,
                replayKind,
                replayEventId,
                replayPayload == null ? null : PayloadSha256.of(replayPayload),
                replayPayload,
                principal,
                reason,
                outcome);
        attempt.complete(outcome, failureCode);
        attemptRepository.saveAndFlush(attempt);
        return new ReplayClaim(false, attempt.getReplayAttemptId(), null, null, null);
    }

    private AttendanceEventDeadLetterReplayAttempt createAttempt(
            AttendanceEventDeadLetter deadLetter,
            String requestId,
            String replayKind,
            String replayEventId,
            String replayPayloadSha256,
            String replayPayload,
            AttendancePrincipal principal,
            String reason,
            String outcome) {
        return AttendanceEventDeadLetterReplayAttempt.create(
                deadLetter,
                requestId,
                replayKind,
                replayEventId,
                replayPayloadSha256,
                replayPayload,
                new AttendanceEventDeadLetterReplayAttempt.AttendancePrincipalSnapshot(
                        principal.userId(), principal.username()),
                reason,
                outcome);
    }

    private AttendanceEventDeadLetterReplayAttempt.AttendancePrincipalSnapshot principalSnapshot(
            AttendancePrincipal principal) {
        return new AttendanceEventDeadLetterReplayAttempt.AttendancePrincipalSnapshot(
                principal.userId(), principal.username());
    }

    private String ownershipFailure(long eventEpoch) {
        AttendanceOwnershipService.OwnershipSnapshot ownership =
                ownershipService.readOwnershipSnapshot().orElse(null);
        if (ownership == null
                || ownership.ownerMode() == null
                || ownership.activeEpoch() == null
                || ownership.activeEpoch() <= 0) {
            return BLOCKED_OWNERSHIP;
        }
        if (!ATTENDANCE_SERVICE_MODE.equals(ownership.ownerMode())) {
            return BLOCKED_NOT_OWNER;
        }
        return ownership.activeEpoch() == eventEpoch ? null : BLOCKED_STALE_EPOCH;
    }

    private String successorOwnershipFailure(
            AttendanceOwnershipService.OwnershipSnapshot ownership,
            LeaveApprovedEvent original) {
        if (ownership == null
                || ownership.ownerMode() == null
                || ownership.activeEpoch() == null
                || ownership.activeEpoch() <= 0) {
            return BLOCKED_OWNERSHIP;
        }
        if (!ATTENDANCE_SERVICE_MODE.equals(ownership.ownerMode())) {
            return BLOCKED_NOT_OWNER;
        }
        return ownership.activeEpoch() <= original.ownershipEpoch()
                ? "ORIGINAL_EPOCH_NOT_STALE"
                : null;
    }

    private ParsedOriginal parseOriginal(AttendanceEventDeadLetter deadLetter) {
        String payload = deadLetter.getRawPayload();
        if (payload == null || !PayloadSha256.of(payload).equals(deadLetter.getPayloadSha256())) {
            return ParsedOriginal.invalid("PAYLOAD_HASH_MISMATCH");
        }
        LeaveApprovedEvent event = parse(payload);
        if (!isValid(event)
                || !event.eventId().equals(deadLetter.getEventId())
                || !topic.equals(deadLetter.getSourceTopic())) {
            return ParsedOriginal.invalid("INVALID_EVENT");
        }
        return new ParsedOriginal(true, event, PayloadSha256.of(payload), null);
    }

    private LeaveApprovedEvent parse(String payload) {
        try {
            return objectMapper.readValue(payload, LeaveApprovedEvent.class);
        } catch (JsonProcessingException exception) {
            return null;
        }
    }

    private String serialize(LeaveApprovedEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize approved-leave successor event", exception);
        }
    }

    private boolean isValid(LeaveApprovedEvent event) {
        if (event == null
                || event.schemaVersion() != LeaveApprovedEvent.SUPPORTED_SCHEMA_VERSION
                || !LeaveApprovedEvent.EVENT_TYPE.equals(event.eventType())
                || !isValidUuid(event.eventId())
                || event.ownershipEpoch() <= 0
                || event.leaveId() == null
                || event.leaveId() <= 0
                || event.employeeId() == null
                || event.employeeId() <= 0
                || event.startDate() == null
                || event.endDate() == null
                || event.endDate().isBefore(event.startDate())
                || event.approvedAt() == null) {
            return false;
        }
        return true;
    }

    private boolean matchesSuccessor(LeaveApprovedEvent original, LeaveApprovedEvent successor) {
        return isValid(original)
                && isValid(successor)
                && !original.eventId().equals(successor.eventId())
                && original.schemaVersion() == successor.schemaVersion()
                && original.eventType().equals(successor.eventType())
                && original.leaveId().equals(successor.leaveId())
                && original.employeeId().equals(successor.employeeId())
                && original.startDate().equals(successor.startDate())
                && original.endDate().equals(successor.endDate())
                && original.approvedAt().equals(successor.approvedAt())
                && original.ownershipEpoch() != successor.ownershipEpoch();
    }

    private boolean isValidUuid(String value) {
        if (value == null) {
            return false;
        }
        try {
            return UUID.fromString(value).toString().equalsIgnoreCase(value);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private AttendanceEventDeadLetter lockDeadLetter(String deadLetterId) {
        return deadLetterRepository.findForUpdate(deadLetterId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Dead-letter record not found"));
    }

    private AttendanceEventDeadLetterReplayAttempt lockAttempt(String replayAttemptId) {
        return attemptRepository.findForUpdate(replayAttemptId)
                .orElseThrow(() -> new com.payroll.attendance.exception.ResourceNotFoundException(
                        "Replay attempt not found"));
    }

    private KafkaRecordPosition position(AttendanceEventDeadLetter deadLetter) {
        return new KafkaRecordPosition(
                deadLetter.getSourceTopic(),
                deadLetter.getSourcePartition(),
                deadLetter.getSourceOffset());
    }

    public record ReplayClaim(
            boolean shouldProcess,
            String replayAttemptId,
            LeaveApprovedEvent event,
            String rawPayload,
            KafkaRecordPosition position) {
    }

    private record ParsedOriginal(
            boolean valid,
            LeaveApprovedEvent event,
            String payloadSha256,
            String failureCode) {
        private static ParsedOriginal invalid(String failureCode) {
            return new ParsedOriginal(false, null, null, failureCode);
        }
    }
}
