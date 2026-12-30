package com.payroll.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.dto.request.LeaveDecisionRequest;
import com.payroll.entity.AttendanceOwnerMode;
import com.payroll.entity.AttendanceOwnershipEpoch;
import com.payroll.entity.Employee;
import com.payroll.entity.LeaveAttendanceOutbox;
import com.payroll.entity.LeaveRequest;
import com.payroll.exception.BadRequestException;
import com.payroll.mapper.LeaveMapper;
import com.payroll.repository.AttendanceRepository;
import com.payroll.repository.EmployeeRepository;
import com.payroll.repository.LeaveAttendanceOutboxRepository;
import com.payroll.repository.LeaveAttendanceReplayCoordinationRepository;
import com.payroll.repository.LeaveRequestRepository;
import com.payroll.security.AttendanceOwnershipService;
import com.payroll.service.LeaveService;
import com.payroll.service.LeaveAttendanceOutboxService;
import com.payroll.service.LeaveAttendanceReplayCoordinationService;
import com.payroll.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leave-approval-tests;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        LeaveServiceImpl.class,
        LeaveAttendanceOutboxService.class,
        LeaveAttendanceReplayCoordinationService.class,
        LeaveApprovalTransactionTest.TestBeans.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class LeaveApprovalTransactionTest {

    @Autowired
    private LeaveService leaveService;
    @Autowired
    private LeaveRequestRepository leaveRequestRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private LeaveAttendanceOutboxRepository outboxRepository;
    @Autowired
    private LeaveAttendanceReplayCoordinationRepository replayCoordinationRepository;
    @Autowired
    private LeaveAttendanceReplayCoordinationService replayCoordinationService;
    @Autowired
    private AttendanceRepository attendanceRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @MockBean
    private LeaveMapper leaveMapper;
    @MockBean
    private NotificationService notificationService;
    @MockBean
    private AttendanceOwnershipService attendanceOwnershipService;

    private TransactionTemplate transactions;

    @BeforeEach
    void clearDatabase() {
        transactions = new TransactionTemplate(transactionManager);
        transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transactions.executeWithoutResult(status -> {
            outboxRepository.deleteAllInBatch();
            replayCoordinationRepository.deleteAllInBatch();
            attendanceRepository.deleteAllInBatch();
            leaveRequestRepository.deleteAllInBatch();
            employeeRepository.deleteAllInBatch();
        });
    }

    @Test
    void rejectionDoesNotCreateApprovalOutboxEvent() {
        Long leaveId = createPendingLeave(AttendanceOwnerMode.ATTENDANCE_SERVICE);

        leaveService.rejectLeave(leaveId, "manager", new LeaveDecisionRequest());

        assertEquals(LeaveRequest.LeaveStatus.REJECTED, leaveStatus(leaveId));
        assertEquals(0, outboxRepository.count());
    }

    @Test
    void concurrentApprovalsProduceOneWinnerAndOneOutboxEvent() throws Exception {
        Long leaveId = createPendingLeave(AttendanceOwnerMode.ATTENDANCE_SERVICE);

        List<Attempt> attempts = race(
                () -> leaveService.approveLeave(leaveId, "manager-a", new LeaveDecisionRequest()),
                () -> leaveService.approveLeave(leaveId, "manager-b", new LeaveDecisionRequest()));

        assertOneWinningTransition(attempts);
        assertEquals(LeaveRequest.LeaveStatus.APPROVED, leaveStatus(leaveId));
        assertEquals(1, outboxRepository.count());
    }

    @Test
    void concurrentApprovalAndRejectionProduceOneWinningTransition() throws Exception {
        Long leaveId = createPendingLeave(AttendanceOwnerMode.ATTENDANCE_SERVICE);

        List<Attempt> attempts = race(
                () -> leaveService.approveLeave(leaveId, "manager-a", new LeaveDecisionRequest()),
                () -> leaveService.rejectLeave(leaveId, "manager-b", new LeaveDecisionRequest()));

        assertOneWinningTransition(attempts);
        LeaveRequest.LeaveStatus status = leaveStatus(leaveId);
        assertTrue(status == LeaveRequest.LeaveStatus.APPROVED || status == LeaveRequest.LeaveStatus.REJECTED);
        assertEquals(status == LeaveRequest.LeaveStatus.APPROVED ? 1 : 0, outboxRepository.count());
    }

    @Test
    void outboxInsertFailureRollsBackLeaveApproval() {
        Long leaveId = createPendingLeave(AttendanceOwnerMode.ATTENDANCE_SERVICE);

        transactions.executeWithoutResult(status -> {
            LeaveRequest leave = leaveRequestRepository.findById(leaveId).orElseThrow();
            LeaveAttendanceOutbox conflictingEvent = new LeaveAttendanceOutbox();
            conflictingEvent.setEventId(UUID.randomUUID().toString());
            conflictingEvent.setLeaveId(leaveId);
            conflictingEvent.setEmployeeId(leave.getEmployee().getId());
            conflictingEvent.setEventType("LeaveApproved");
            conflictingEvent.setSchemaVersion((short) 1);
            conflictingEvent.setOwnershipEpoch(1L);
            conflictingEvent.setPayload("{}");
            conflictingEvent.setStatus("PENDING");
            conflictingEvent.setNextAttemptAt(LocalDateTime.now());
            outboxRepository.saveAndFlush(conflictingEvent);
        });

        assertThrows(RuntimeException.class,
                () -> leaveService.approveLeave(leaveId, "manager", new LeaveDecisionRequest()));

        assertEquals(LeaveRequest.LeaveStatus.PENDING, leaveStatus(leaveId));
        assertEquals(1, outboxRepository.count());
    }

    @Test
    void durableReplayClaimPreventsConcurrentLeaveRejectionUntilReleased() {
        Long leaveId = createPendingLeave(AttendanceOwnerMode.ATTENDANCE_SERVICE);
        leaveService.approveLeave(leaveId, "manager", new LeaveDecisionRequest());
        String replayAttemptId = UUID.randomUUID().toString();
        var operator = new com.payroll.security.EmployeeAuthContextResponse(
                91L, "admin-91", "ADMIN", true, null);

        replayCoordinationService.claimApprovedLeave(leaveId, replayAttemptId, operator);

        BadRequestException failure = assertThrows(
                BadRequestException.class,
                () -> leaveService.rejectLeave(leaveId, "manager", new LeaveDecisionRequest()));
        assertTrue(failure.getMessage().contains("replay"));
        assertEquals(LeaveRequest.LeaveStatus.APPROVED, leaveStatus(leaveId));
        assertEquals(replayAttemptId, replayCoordinationRepository.findById(leaveId)
                .orElseThrow().getActiveReplayAttemptId());

        replayCoordinationService.releaseClaim(leaveId, replayAttemptId);
        assertEquals(null, replayCoordinationRepository.findById(leaveId)
                .orElseThrow().getActiveReplayAttemptId());
    }

    @Test
    void concurrentRejectionCannotAcquireReplayClaimForUnapprovedLeave() throws Exception {
        Long leaveId = createPendingLeave(AttendanceOwnerMode.ATTENDANCE_SERVICE);
        String replayAttemptId = UUID.randomUUID().toString();
        var operator = new com.payroll.security.EmployeeAuthContextResponse(
                91L, "admin-91", "ADMIN", true, null);

        List<Attempt> attempts = race(
                () -> replayCoordinationService.claimApprovedLeave(leaveId, replayAttemptId, operator),
                () -> leaveService.rejectLeave(leaveId, "manager", new LeaveDecisionRequest()));

        assertTrue(attempts.stream().anyMatch(Attempt::succeeded));
        assertEquals(LeaveRequest.LeaveStatus.REJECTED, leaveStatus(leaveId));
        assertEquals(null, replayCoordinationRepository.findById(leaveId)
                .map(com.payroll.entity.LeaveAttendanceReplayCoordination::getActiveReplayAttemptId)
                .orElse(null));
    }

    private Long createPendingLeave(AttendanceOwnerMode ownerMode) {
        return transactions.execute(status -> {
            String suffix = UUID.randomUUID().toString();
            Employee employee = employeeRepository.saveAndFlush(Employee.builder()
                    .employeeCode("T-" + suffix.substring(0, 12))
                    .firstName("Test")
                    .lastName("Worker")
                    .email(suffix + "@example.test")
                    .build());

            AttendanceOwnershipEpoch ownership = new AttendanceOwnershipEpoch();
            ownership.setSingletonId(1);
            ownership.setOwnerMode(ownerMode);
            ownership.setActiveEpoch(1L);
            when(attendanceOwnershipService.lockCurrentForLeaveApproval()).thenReturn(ownership);

            return leaveRequestRepository.saveAndFlush(LeaveRequest.builder()
                    .employee(employee)
                    .startDate(LocalDate.of(2026, 12, 24))
                    .endDate(LocalDate.of(2026, 12, 24))
                    .status(LeaveRequest.LeaveStatus.PENDING)
                    .build()).getId();
        });
    }

    private LeaveRequest.LeaveStatus leaveStatus(Long leaveId) {
        return transactions.execute(status ->
                leaveRequestRepository.findById(leaveId).orElseThrow().getStatus());
    }

    private List<Attempt> race(Runnable first, Runnable second) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Attempt>> futures = new ArrayList<>();
            futures.add(executor.submit(() -> invokeAtStart(first, ready, start)));
            futures.add(executor.submit(() -> invokeAtStart(second, ready, start)));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            return List.of(
                    futures.get(0).get(20, TimeUnit.SECONDS),
                    futures.get(1).get(20, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private Attempt invokeAtStart(Runnable action, CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent test did not start");
        }
        try {
            action.run();
            return new Attempt(true, null);
        } catch (RuntimeException exception) {
            return new Attempt(false, exception);
        }
    }

    private void assertOneWinningTransition(List<Attempt> attempts) {
        assertEquals(1, attempts.stream().filter(Attempt::succeeded).count(), attempts.toString());
        Attempt loser = attempts.stream().filter(attempt -> !attempt.succeeded()).findFirst().orElseThrow();
        assertInstanceOf(BadRequestException.class, loser.failure());
    }

    private record Attempt(boolean succeeded, RuntimeException failure) {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TestBeans {
        @Bean
        @Primary
        ObjectMapper testObjectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }
}
