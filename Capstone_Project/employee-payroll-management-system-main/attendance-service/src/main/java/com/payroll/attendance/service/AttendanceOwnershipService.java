package com.payroll.attendance.service;

import com.payroll.attendance.entity.AttendanceOwnershipRecord;
import com.payroll.attendance.exception.AttendanceOwnershipException;
import com.payroll.attendance.repository.AttendanceOwnershipRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AttendanceOwnershipService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AttendanceOwnershipService.class);
    private static final int SINGLETON_ID = 1;
    private static final String ATTENDANCE_SERVICE_MODE = "ATTENDANCE_SERVICE";

    private final AttendanceOwnershipRepository ownershipRepository;
    private final String configuredEpoch;

    public AttendanceOwnershipService(
            AttendanceOwnershipRepository ownershipRepository,
            @Value("${app.attendance.ownership-epoch:}") String configuredEpoch) {
        this.ownershipRepository = ownershipRepository;
        this.configuredEpoch = configuredEpoch;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void assertWriteOwnership() {
        long serviceEpoch = parseConfiguredEpoch();
        AttendanceOwnershipRecord ownership;
        try {
            ownership = ownershipRepository.findForWrite(SINGLETON_ID)
                    .orElseThrow(() -> ownershipUnavailable("Attendance ownership record is missing"));
        } catch (DataAccessException exception) {
            LOGGER.error("Could not read the attendance ownership record; rejecting attendance write");
            throw new AttendanceOwnershipException("Attendance write ownership is unavailable");
        }

        if (ownership.getSingletonId() == null
                || ownership.getSingletonId() != SINGLETON_ID
                || ownership.getOwnerMode() == null
                || ownership.getActiveEpoch() == null
                || ownership.getActiveEpoch() <= 0) {
            throw ownershipUnavailable("Attendance ownership record is invalid");
        }
        if (!ATTENDANCE_SERVICE_MODE.equals(ownership.getOwnerMode())) {
            throw new AttendanceOwnershipException(
                    "AttendanceService is not the active attendance owner");
        }
        if (ownership.getActiveEpoch() != serviceEpoch) {
            throw new AttendanceOwnershipException(
                    "AttendanceService ownership epoch does not match the active epoch");
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public EventOwnershipDecision checkEventOwnership(long eventEpoch) {
        AttendanceOwnershipRecord ownership;
        try {
            ownership = ownershipRepository.findForWrite(SINGLETON_ID).orElse(null);
        } catch (DataAccessException exception) {
            LOGGER.error("Could not read the attendance ownership record while processing a leave event", exception);
            throw exception;
        }

        if (ownership == null) {
            return EventOwnershipDecision.MISSING;
        }
        if (ownership.getSingletonId() == null
                || ownership.getSingletonId() != SINGLETON_ID
                || ownership.getOwnerMode() == null
                || ownership.getActiveEpoch() == null
                || ownership.getActiveEpoch() <= 0) {
            return EventOwnershipDecision.INVALID;
        }
        if (!ATTENDANCE_SERVICE_MODE.equals(ownership.getOwnerMode())) {
            return EventOwnershipDecision.NOT_OWNER;
        }
        return ownership.getActiveEpoch() == eventEpoch
                ? EventOwnershipDecision.ACTIVE
                : EventOwnershipDecision.STALE_EPOCH;
    }

    @Transactional(readOnly = true)
    public Optional<OwnershipSnapshot> readOwnershipSnapshot() {
        return ownershipRepository.findOwnershipSnapshot(SINGLETON_ID)
                .map(snapshot -> new OwnershipSnapshot(
                        snapshot.getOwnerMode(),
                        snapshot.getActiveEpoch()));
    }

    public enum EventOwnershipDecision {
        ACTIVE,
        MISSING,
        INVALID,
        NOT_OWNER,
        STALE_EPOCH
    }

    public record OwnershipSnapshot(String ownerMode, Long activeEpoch) {
    }

    private long parseConfiguredEpoch() {
        if (configuredEpoch == null || configuredEpoch.isBlank()) {
            throw ownershipUnavailable("AttendanceService ownership epoch is not configured");
        }
        try {
            long epoch = Long.parseLong(configuredEpoch);
            if (epoch <= 0) {
                throw ownershipUnavailable("AttendanceService ownership epoch is invalid");
            }
            return epoch;
        } catch (NumberFormatException exception) {
            throw ownershipUnavailable("AttendanceService ownership epoch is invalid");
        }
    }

    private AttendanceOwnershipException ownershipUnavailable(String safeReason) {
        LOGGER.error("{}; rejecting attendance write", safeReason);
        return new AttendanceOwnershipException("Attendance write ownership is unavailable");
    }
}
