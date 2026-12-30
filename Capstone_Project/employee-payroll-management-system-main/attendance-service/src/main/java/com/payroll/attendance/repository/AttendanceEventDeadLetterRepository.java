package com.payroll.attendance.repository;

import com.payroll.attendance.entity.AttendanceEventDeadLetter;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.time.LocalDateTime;

public interface AttendanceEventDeadLetterRepository
        extends JpaRepository<AttendanceEventDeadLetter, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select deadLetter from AttendanceEventDeadLetter deadLetter "
            + "where deadLetter.deadLetterId = :deadLetterId")
    Optional<AttendanceEventDeadLetter> findForUpdate(
            @Param("deadLetterId") String deadLetterId);

    boolean existsBySourceTopicAndSourcePartitionAndSourceOffset(
            String sourceTopic,
            int sourcePartition,
            long sourceOffset);

    Optional<AttendanceEventDeadLetter> findBySourceTopicAndSourcePartitionAndSourceOffset(
            String sourceTopic,
            int sourcePartition,
            long sourceOffset);

    Page<AttendanceEventDeadLetter> findByStatusOrderByCreatedAtAsc(
            String status,
            Pageable pageable);

    @Modifying
    @Query("""
            update AttendanceEventDeadLetter deadLetter
            set deadLetter.status = 'RESOLVED', deadLetter.resolvedAt = :resolvedAt
            where deadLetter.eventId = :eventId
              and deadLetter.payloadSha256 = :payloadSha256
              and deadLetter.status in ('OPEN', 'REPLAYING')
            """)
    int resolveOpenEntries(
            @Param("eventId") String eventId,
            @Param("payloadSha256") String payloadSha256,
            @Param("resolvedAt") LocalDateTime resolvedAt);
}
