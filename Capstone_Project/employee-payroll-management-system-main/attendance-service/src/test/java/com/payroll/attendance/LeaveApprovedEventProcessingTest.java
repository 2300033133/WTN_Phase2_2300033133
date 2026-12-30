package com.payroll.attendance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.attendance.entity.Attendance;
import com.payroll.attendance.entity.AttendanceEventDeadLetter;
import com.payroll.attendance.entity.AttendanceEventInbox;
import com.payroll.attendance.messaging.AttendanceEventFailureService;
import com.payroll.attendance.messaging.KafkaRecordPosition;
import com.payroll.attendance.messaging.LeaveApprovedEvent;
import com.payroll.attendance.messaging.LeaveApprovedEventConsumer;
import com.payroll.attendance.messaging.LeaveEventProcessingResult;
import com.payroll.attendance.messaging.PayloadSha256;
import com.payroll.attendance.repository.AttendanceEventDeadLetterRepository;
import com.payroll.attendance.repository.AttendanceEventInboxRepository;
import com.payroll.attendance.repository.AttendanceRepository;
import com.payroll.attendance.service.LeaveApprovedEventProcessor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.support.Acknowledgment;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:attendance-leave-events;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.attendance.ownership-epoch=",
        "app.attendance.kafka-consumer-enabled=false",
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
class LeaveApprovedEventProcessingTest {

    private static final String TOPIC = "leave.approved.v1";
    private static final LocalDate START = LocalDate.of(2025, 2, 10);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LeaveApprovedEventProcessor processor;

    @Autowired
    private LeaveApprovedEventConsumer consumer;

    @Autowired
    private AttendanceEventFailureService failureService;

    @Autowired
    private AttendanceEventInboxRepository inboxRepository;

    @Autowired
    private AttendanceEventDeadLetterRepository deadLetterRepository;

    @Autowired
    private AttendanceRepository attendanceRepository;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("delete from attendance_event_dead_letter");
        jdbcTemplate.update("delete from attendance_event_inbox");
        jdbcTemplate.update("delete from attendance");
        jdbcTemplate.update("delete from attendance_ownership_epoch");
        jdbcTemplate.update("delete from employees");
        jdbcTemplate.update(
                "insert into attendance_ownership_epoch (singleton_id, owner_mode, active_epoch) values (1, 'ATTENDANCE_SERVICE', 9)");
        jdbcTemplate.update(
                "insert into employees (id, first_name, last_name) values (1, 'Test', 'Employee')");
        jdbcTemplate.execute(
                "create unique index if not exists uq_test_attendance_employee_date "
                        + "on attendance (employee_id, attendance_date)");
    }

    @Test
    void appliesApprovedLeaveAndAcknowledgesOnlyAfterCommit() throws Exception {
        LeaveApprovedEvent event = event(UUID.randomUUID().toString(), START, START.plusDays(1), 9);
        String payload = objectMapper.writeValueAsString(event);
        AtomicInteger rowsVisibleAtAcknowledgment = new AtomicInteger(-1);
        Acknowledgment acknowledgment = () -> rowsVisibleAtAcknowledgment.set(
                jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class));

        consumer.consume(record(payload, 11), acknowledgment);

        assertThat(rowsVisibleAtAcknowledgment).hasValue(2);
        assertThat(attendanceRepository.findByEmployeeIdAndAttendanceDate(1L, START))
                .get()
                .extracting(Attendance::getStatus)
                .isEqualTo(Attendance.AttendanceStatus.ON_LEAVE);
        assertThat(inboxRepository.findById(event.eventId()).orElseThrow().getStatus())
                .isEqualTo(AttendanceEventInbox.PROCESSED);
    }

    @Test
    void duplicateDeliveryDoesNotAddAttendanceAgain() throws Exception {
        LeaveApprovedEvent event = event(UUID.randomUUID().toString(), START, START, 9);
        String payload = objectMapper.writeValueAsString(event);
        KafkaRecordPosition position = position(12);

        assertThat(processor.process(event, payload, position))
                .isEqualTo(LeaveEventProcessingResult.PROCESSED);
        assertThat(processor.process(event, payload, position))
                .isEqualTo(LeaveEventProcessingResult.DUPLICATE);

        assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isEqualTo(1);
    }

    @Test
    void conflictingPayloadForSameEventIdIsDeadLetteredWithoutAttendanceChanges() throws Exception {
        String eventId = UUID.randomUUID().toString();
        LeaveApprovedEvent original = event(eventId, START, START, 9);
        LeaveApprovedEvent conflicting = event(eventId, START.plusDays(2), START.plusDays(2), 9);
        String originalPayload = objectMapper.writeValueAsString(original);
        String conflictingPayload = objectMapper.writeValueAsString(conflicting);

        processor.process(original, originalPayload, position(13));
        assertThat(processor.process(conflicting, conflictingPayload, position(14)))
                .isEqualTo(LeaveEventProcessingResult.CONFLICT);

        assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isEqualTo(1);
        assertThat(deadLetterRepository.findAll())
                .singleElement()
                .extracting(AttendanceEventDeadLetter::getFailureCode)
                .isEqualTo("EVENT_ID_PAYLOAD_CONFLICT");
    }

    @Test
    void staleEpochIsHeldAndDurablyRecorded() throws Exception {
        LeaveApprovedEvent stale = event(UUID.randomUUID().toString(), START, START, 8);
        String payload = objectMapper.writeValueAsString(stale);

        assertThat(processor.process(stale, payload, position(15)))
                .isEqualTo(LeaveEventProcessingResult.HELD);

        assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isZero();
        assertThat(inboxRepository.findById(stale.eventId()).orElseThrow().getStatus())
                .isEqualTo(AttendanceEventInbox.HELD);
        assertThat(deadLetterRepository.findAll())
                .singleElement()
                .extracting(AttendanceEventDeadLetter::getFailureCode)
                .isEqualTo("OWNERSHIP_EPOCH_MISMATCH");
    }

    @Test
    void legacyOwnershipHoldsEventWithoutWritingAttendance() throws Exception {
        setOwnership("LEGACY", 1);
        LeaveApprovedEvent event = event(UUID.randomUUID().toString(), START, START, 1);
        String payload = objectMapper.writeValueAsString(event);

        assertThat(processor.process(event, payload, position(16)))
                .isEqualTo(LeaveEventProcessingResult.HELD);

        assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isZero();
        assertThat(deadLetterRepository.findAll())
                .singleElement()
                .extracting(AttendanceEventDeadLetter::getFailureCode)
                .isEqualTo("ATTENDANCE_SERVICE_NOT_OWNER");
    }

    @Test
    void heldEventCanBeReplayedAfterOwnershipBecomesActive() throws Exception {
        LocalDateTime checkIn = LocalDateTime.of(2025, 2, 10, 9, 0);
        LocalDateTime checkOut = LocalDateTime.of(2025, 2, 10, 17, 0);
        insertAttendance(START, "PRESENT", checkIn, checkOut);

        setOwnership("LEGACY", 1);
        LeaveApprovedEvent staleEvent = event(UUID.randomUUID().toString(), START, START, 1);
        String stalePayload = objectMapper.writeValueAsString(staleEvent);
        assertThat(processor.process(staleEvent, stalePayload, position(22)))
                .isEqualTo(LeaveEventProcessingResult.HELD);

        LeaveApprovedEvent activeEvent = event(
                UUID.randomUUID().toString(), START.plusDays(1), START.plusDays(1), 2);
        String activePayload = objectMapper.writeValueAsString(activeEvent);
        assertThat(processor.process(activeEvent, activePayload, position(23)))
                .isEqualTo(LeaveEventProcessingResult.HELD);
        assertAttendance(START, "PRESENT", checkIn, checkOut);
        assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isEqualTo(1);
        assertThat(deadLetterRepository.findAll())
                .allSatisfy(deadLetter ->
                        assertThat(deadLetter.getStatus()).isEqualTo(AttendanceEventDeadLetter.OPEN));

        setOwnership("ATTENDANCE_SERVICE", 2);
        assertThat(processor.process(staleEvent, stalePayload, position(24)))
                .isEqualTo(LeaveEventProcessingResult.HELD);
        assertThat(inboxRepository.findById(staleEvent.eventId()).orElseThrow().getStatus())
                .isEqualTo(AttendanceEventInbox.HELD);
        assertAttendance(START, "PRESENT", checkIn, checkOut);
        assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isEqualTo(1);
        assertThat(deadLetterRepository.findAll())
                .filteredOn(deadLetter -> staleEvent.eventId().equals(deadLetter.getEventId()))
                .hasSize(2)
                .allSatisfy(deadLetter ->
                        assertThat(deadLetter.getStatus()).isEqualTo(AttendanceEventDeadLetter.OPEN));

        assertThat(processor.process(activeEvent, activePayload, position(25)))
                .isEqualTo(LeaveEventProcessingResult.PROCESSED);

        assertThat(inboxRepository.findById(activeEvent.eventId()).orElseThrow().getStatus())
                .isEqualTo(AttendanceEventInbox.PROCESSED);
        assertAttendance(START, "PRESENT", checkIn, checkOut);
        assertAttendance(START.plusDays(1), "ON_LEAVE", null, null);
        assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isEqualTo(2);
        assertThat(deadLetterRepository.findAll())
                .filteredOn(deadLetter -> activeEvent.eventId().equals(deadLetter.getEventId()))
                .singleElement()
                .extracting(AttendanceEventDeadLetter::getStatus)
                .isEqualTo(AttendanceEventDeadLetter.RESOLVED);
        assertThat(deadLetterRepository.findAll())
                .filteredOn(deadLetter -> staleEvent.eventId().equals(deadLetter.getEventId()))
                .allSatisfy(deadLetter ->
                        assertThat(deadLetter.getStatus()).isEqualTo(AttendanceEventDeadLetter.OPEN));
    }

    @Test
    void concurrentDuplicateDeliveryIsIdempotent() throws Exception {
        LeaveApprovedEvent event = event(UUID.randomUUID().toString(), START, START, 9);
        String payload = objectMapper.writeValueAsString(event);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<LeaveEventProcessingResult> first = executor.submit(() -> processAfterBarrier(
                    event, payload, position(17), ready, start));
            Future<LeaveEventProcessingResult> second = executor.submit(() -> processAfterBarrier(
                    event, payload, position(17), ready, start));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            assertThat(first.get(15, TimeUnit.SECONDS))
                    .isIn(LeaveEventProcessingResult.PROCESSED, LeaveEventProcessingResult.DUPLICATE);
            assertThat(second.get(15, TimeUnit.SECONDS))
                    .isIn(LeaveEventProcessingResult.PROCESSED, LeaveEventProcessingResult.DUPLICATE);
            assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void transactionRollsBackAttendanceAndInboxThenRetryCanRecover() throws Exception {
        LeaveApprovedEvent event = event(UUID.randomUUID().toString(), START, START.plusDays(1), 9);
        String payload = objectMapper.writeValueAsString(event);
        jdbcTemplate.execute(
                "alter table attendance add constraint chk_test_block_leave_date "
                        + "check (attendance_date <> DATE '2025-02-11')");

        assertThatThrownBy(() -> consumer.consume(record(payload, 18), () -> {
        }))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isZero();
        AttendanceEventInbox retry = inboxRepository.findById(event.eventId()).orElseThrow();
        assertThat(retry.getStatus()).isEqualTo(AttendanceEventInbox.RETRY_WAIT);
        assertThat(retry.getAttemptCount()).isEqualTo(1);

        jdbcTemplate.execute("alter table attendance drop constraint chk_test_block_leave_date");
        AtomicInteger rowsVisibleAtAcknowledgment = new AtomicInteger(-1);
        consumer.consume(record(payload, 18), () -> rowsVisibleAtAcknowledgment.set(
                jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)));
        assertThat(rowsVisibleAtAcknowledgment).hasValue(2);
        assertThat(inboxRepository.findById(event.eventId()).orElseThrow().getStatus())
                .isEqualTo(AttendanceEventInbox.PROCESSED);
        assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isEqualTo(2);
    }

    @Test
    void existingAttendanceStatusesArePreservedExceptAbsent() throws Exception {
        LocalDate present = START;
        LocalDate halfDay = START.plusDays(1);
        LocalDate onLeave = START.plusDays(2);
        LocalDate absent = START.plusDays(3);
        LocalDate missing = START.plusDays(4);
        LocalDateTime checkIn = LocalDateTime.of(2025, 2, 10, 9, 0);
        LocalDateTime checkOut = LocalDateTime.of(2025, 2, 10, 17, 0);
        insertAttendance(present, "PRESENT", checkIn, checkOut);
        insertAttendance(halfDay, "HALF_DAY", checkIn, null);
        insertAttendance(onLeave, "ON_LEAVE", null, null);
        insertAttendance(absent, "ABSENT", checkIn, checkOut);
        LeaveApprovedEvent event = event(UUID.randomUUID().toString(), present, missing, 9);

        processor.process(event, objectMapper.writeValueAsString(event), position(19));

        assertAttendance(present, "PRESENT", checkIn, checkOut);
        assertAttendance(halfDay, "HALF_DAY", checkIn, null);
        assertAttendance(onLeave, "ON_LEAVE", null, null);
        assertAttendance(absent, "ON_LEAVE", null, null);
        assertAttendance(missing, "ON_LEAVE", null, null);
    }

    @Test
    void terminalFailureStoresRecoverablePayloadAndDoesNotTouchAttendance() {
        String rawPayload = "not-json";
        failureService.recordTerminalFailure(
                new ConsumerRecord<>(TOPIC, 0, 20L, "key", rawPayload),
                "INVALID_EVENT");

        assertThat(deadLetterRepository.findAll())
                .singleElement()
                .satisfies(deadLetter -> {
                    assertThat(deadLetter.getRawPayload()).isEqualTo(rawPayload);
                    assertThat(deadLetter.getStatus()).isEqualTo(AttendanceEventDeadLetter.OPEN);
                    assertThat(deadLetter.getFailureCode()).isEqualTo("INVALID_EVENT");
                });
        assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isZero();
    }

    @Test
    void exhaustedRetriesPersistInboxDeadLetterStateAndPayload() throws Exception {
        LeaveApprovedEvent event = event(UUID.randomUUID().toString(), START, START, 9);
        String payload = objectMapper.writeValueAsString(event);
        failureService.recordRetryableFailure(
                event, PayloadSha256.of(payload), "DATABASE_FAILURE");

        failureService.recordTerminalFailure(
                new ConsumerRecord<>(TOPIC, 0, 21L, "1", payload),
                "RETRIES_EXHAUSTED");

        assertThat(inboxRepository.findById(event.eventId()).orElseThrow().getStatus())
                .isEqualTo(AttendanceEventInbox.DEAD_LETTER);
        assertThat(deadLetterRepository.findAll())
                .singleElement()
                .satisfies(deadLetter -> {
                    assertThat(deadLetter.getRawPayload()).isEqualTo(payload);
                    assertThat(deadLetter.getFailureCode()).isEqualTo("RETRIES_EXHAUSTED");
                    assertThat(deadLetter.getAttemptCount()).isEqualTo(1);
                });
    }

    private LeaveEventProcessingResult processAfterBarrier(
            LeaveApprovedEvent event,
            String payload,
            KafkaRecordPosition position,
            CountDownLatch ready,
            CountDownLatch start) throws InterruptedException {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent test did not start");
        }
        for (int attempt = 0; attempt < 4; attempt++) {
            try {
                return processor.process(event, payload, position);
            } catch (RuntimeException exception) {
                if (attempt == 3) {
                    throw exception;
                }
                Thread.sleep(25);
            }
        }
        throw new IllegalStateException("Concurrent event retry limit exceeded");
    }

    private void insertAttendance(
            LocalDate date,
            String status,
            LocalDateTime checkIn,
            LocalDateTime checkOut) {
        jdbcTemplate.update(
                "insert into attendance (employee_id, attendance_date, check_in_time, check_out_time, status) "
                        + "values (1, ?, ?, ?, ?)",
                date, checkIn, checkOut, status);
    }

    private void assertAttendance(
            LocalDate date,
            String status,
            LocalDateTime checkIn,
            LocalDateTime checkOut) {
        Attendance attendance = attendanceRepository
                .findByEmployeeIdAndAttendanceDate(1L, date)
                .orElseThrow();
        assertThat(attendance.getStatus().name()).isEqualTo(status);
        assertThat(attendance.getCheckInTime()).isEqualTo(checkIn);
        assertThat(attendance.getCheckOutTime()).isEqualTo(checkOut);
    }

    private void setOwnership(String mode, long epoch) {
        jdbcTemplate.update("delete from attendance_ownership_epoch");
        jdbcTemplate.update(
                "insert into attendance_ownership_epoch (singleton_id, owner_mode, active_epoch) values (1, ?, ?)",
                mode, epoch);
    }

    private LeaveApprovedEvent event(
            String eventId,
            LocalDate start,
            LocalDate end,
            long ownershipEpoch) {
        return new LeaveApprovedEvent(
                1,
                eventId,
                "LeaveApproved",
                ownershipEpoch,
                101L,
                1L,
                start,
                end,
                LocalDateTime.of(2025, 2, 1, 10, 0));
    }

    private KafkaRecordPosition position(long offset) {
        return new KafkaRecordPosition(TOPIC, 0, offset);
    }

    private ConsumerRecord<String, String> record(String payload, long offset) {
        return new ConsumerRecord<>(TOPIC, 0, offset, "1", payload);
    }
}
