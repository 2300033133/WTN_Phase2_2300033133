package com.payroll.attendance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.attendance.entity.AttendanceEventDeadLetter;
import com.payroll.attendance.entity.AttendanceEventDeadLetterRecovery;
import com.payroll.attendance.entity.AttendanceEventDeadLetterReplayAttempt;
import com.payroll.attendance.entity.AttendanceEventInbox;
import com.payroll.attendance.messaging.LeaveApprovedEvent;
import com.payroll.attendance.messaging.PayloadSha256;
import com.payroll.attendance.repository.AttendanceEventDeadLetterRepository;
import com.payroll.attendance.repository.AttendanceEventDeadLetterRecoveryRepository;
import com.payroll.attendance.repository.AttendanceEventDeadLetterReplayAttemptRepository;
import com.payroll.attendance.repository.AttendanceEventInboxRepository;
import com.payroll.attendance.exception.LeaveStatusVerificationException;
import com.payroll.attendance.security.BackendAuthContextClient;
import com.payroll.attendance.security.BackendLeaveReplayCoordinationClient;
import com.payroll.attendance.security.EmployeeAuthContextResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:attendance-dead-letter-replay;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=15000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.attendance.ownership-epoch=7",
        "app.attendance.kafka-consumer-enabled=false",
        "eureka.client.enabled=false",
        "eureka.client.register-with-eureka=false",
        "eureka.client.fetch-registry=false"
})
@AutoConfigureMockMvc
class AttendanceDeadLetterReplayIntegrationTest {

    private static final String TOPIC = "leave.approved.v1";
    private static final LocalDate DATE = LocalDate.of(2025, 2, 10);
    private final AtomicLong sourceOffset = new AtomicLong();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AttendanceEventDeadLetterRepository deadLetterRepository;

    @Autowired
    private AttendanceEventDeadLetterReplayAttemptRepository attemptRepository;

    @Autowired
    private AttendanceEventDeadLetterRecoveryRepository recoveryRepository;

    @Autowired
    private AttendanceEventInboxRepository inboxRepository;

    @MockBean
    private BackendAuthContextClient authContextClient;

    @MockBean
    private BackendLeaveReplayCoordinationClient coordinationClient;

    @BeforeEach
    void setUp() {
        sourceOffset.set(0);
        jdbcTemplate.update("delete from attendance_event_dead_letter_recovery");
        jdbcTemplate.update("delete from attendance_event_dead_letter_replay_attempt");
        jdbcTemplate.update("delete from attendance_event_dead_letter");
        jdbcTemplate.update("delete from attendance_event_inbox");
        jdbcTemplate.update("delete from attendance");
        jdbcTemplate.update("delete from attendance_ownership_epoch");
        jdbcTemplate.update("delete from employees");
        jdbcTemplate.update(
                "insert into attendance_ownership_epoch (singleton_id, owner_mode, active_epoch) "
                        + "values (1, 'ATTENDANCE_SERVICE', 7)");
        jdbcTemplate.update(
                "insert into employees (id, first_name, last_name) values (1, 'Test', 'Employee')");

        when(authContextClient.validate(anyString())).thenAnswer(invocation -> {
            String[] token = ((String) invocation.getArgument(0)).substring("Bearer ".length()).split(":");
            return new EmployeeAuthContextResponse(
                    Long.valueOf(token[1]),
                    "operator-" + token[1],
                    token[0],
                    true,
                    null);
        });
        org.mockito.Mockito.doNothing().when(coordinationClient)
                .claimApprovedLeave(anyLong(), anyString(), anyString());
        org.mockito.Mockito.doNothing().when(coordinationClient)
                .releaseClaim(anyLong(), anyString(), anyString());
        when(coordinationClient.findActiveClaim(anyLong(), anyString()))
                .thenReturn(java.util.Optional.empty());
    }

    @Test
    void rejectsNonAdminInspectionAndReplay() throws Exception {
        mockMvc.perform(get("/api/admin/attendance-dead-letters")
                        .header("Authorization", "Bearer HR:21"))
                .andExpect(status().isForbidden());

        AttendanceEventDeadLetter deadLetter = createDeadLetter(7, 1);
        mockMvc.perform(post("/api/admin/attendance-dead-letters/{id}/replay", deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer HR:21")
                        .contentType("application/json")
                        .content(replayRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/attendance-dead-letters/{id}/recover", deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer HR:21")
                        .contentType("application/json")
                        .content(recoveryRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256())))
                .andExpect(status().isForbidden());

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance_event_dead_letter_replay_attempt", Integer.class)).isZero();
    }

    @Test
    void auditsAndBlocksReplayWhenOwnershipIsLegacyOrEventEpochIsStale() throws Exception {
        AttendanceEventDeadLetter legacy = createDeadLetter(7, 1);
        jdbcTemplate.update(
                "update attendance_ownership_epoch set owner_mode = 'LEGACY' where singleton_id = 1");

        mockMvc.perform(post("/api/admin/attendance-dead-letters/{id}/replay", legacy.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(replayRequest(UUID.randomUUID().toString(), legacy.getPayloadSha256())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("BLOCKED_NOT_OWNER"));

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "select status from attendance_event_dead_letter where dead_letter_id = ?",
                String.class, legacy.getDeadLetterId())).isEqualTo(AttendanceEventDeadLetter.OPEN);

        jdbcTemplate.update(
                "update attendance_ownership_epoch set owner_mode = 'ATTENDANCE_SERVICE' where singleton_id = 1");
        AttendanceEventDeadLetter stale = createDeadLetter(6, 2);

        mockMvc.perform(post("/api/admin/attendance-dead-letters/{id}/replay", stale.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(replayRequest(UUID.randomUUID().toString(), stale.getPayloadSha256())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("BLOCKED_STALE_EPOCH"));

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance_event_dead_letter_replay_attempt where outcome in "
                        + "('BLOCKED_NOT_OWNER', 'BLOCKED_STALE_EPOCH')", Integer.class)).isEqualTo(2);
    }

    @Test
    void duplicateRequestReusesAttemptAndSuccessfulReplayProcessesOriginalPayload() throws Exception {
        AttendanceEventDeadLetter deadLetter = createDeadLetter(7, 1);
        String requestId = UUID.randomUUID().toString();
        String request = replayRequest(requestId, deadLetter.getPayloadSha256());

        String firstResponse = mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/{id}/replay", deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("PROCESSED"))
                .andReturn().getResponse().getContentAsString();
        String attemptId = objectMapper.readTree(firstResponse)
                .path("data").path("replayAttemptId").asText();

        mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/{id}/replay", deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.replayAttemptId").value(attemptId))
                .andExpect(jsonPath("$.data.outcome").value("PROCESSED"));

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance where employee_id = 1 and attendance_date = ?",
                Integer.class, DATE)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "select payload_sha256 from attendance_event_inbox where event_id = ?",
                String.class, deadLetter.getEventId())).isEqualTo(deadLetter.getPayloadSha256());
        assertThat(jdbcTemplate.queryForObject(
                "select status from attendance_event_dead_letter where dead_letter_id = ?",
                String.class, deadLetter.getDeadLetterId())).isEqualTo(AttendanceEventDeadLetter.RESOLVED);
    }

    @Test
    void concurrentDuplicateRequestsCreateOneAttemptAndOneAttendanceChange() throws Exception {
        AttendanceEventDeadLetter deadLetter = createDeadLetter(7, 1);
        String request = replayRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<String> first = executor.submit(() -> replayAtSameTime(deadLetter, request, start));
            Future<String> second = executor.submit(() -> replayAtSameTime(deadLetter, request, start));
            start.countDown();

            String firstAttemptId = objectMapper.readTree(first.get()).path("data").path("replayAttemptId").asText();
            String secondAttemptId = objectMapper.readTree(second.get()).path("data").path("replayAttemptId").asText();
            assertThat(firstAttemptId).isEqualTo(secondAttemptId);
            assertThat(jdbcTemplate.queryForObject(
                    "select count(*) from attendance_event_dead_letter_replay_attempt", Integer.class)).isEqualTo(1);
            assertThat(jdbcTemplate.queryForObject(
                    "select count(*) from attendance where employee_id = 1 and attendance_date = ?",
                    Integer.class, DATE)).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void concurrentDifferentReplayRequestsOnlyProcessTheClaimedDeadLetter() throws Exception {
        AttendanceEventDeadLetter deadLetter = createDeadLetter(7, 1);
        CountDownLatch coordinationEntered = new CountDownLatch(1);
        CountDownLatch finishCoordination = new CountDownLatch(1);
        doAnswer(invocation -> {
            coordinationEntered.countDown();
            if (!finishCoordination.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting to release test coordination");
            }
            return null;
        }).when(coordinationClient).claimApprovedLeave(anyLong(), anyString(), anyString());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<String> first = executor.submit(() -> replayAtSameTime(
                    deadLetter,
                    replayRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256()),
                    new CountDownLatch(0)));
            assertThat(coordinationEntered.await(10, TimeUnit.SECONDS)).isTrue();
            Future<String> second = executor.submit(() -> replayAtSameTime(
                    deadLetter,
                    replayRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256()),
                    new CountDownLatch(0)));

            finishCoordination.countDown();
            assertThat(objectMapper.readTree(first.get(15, TimeUnit.SECONDS))
                    .path("data").path("outcome").asText()).isEqualTo("PROCESSED");
            assertThat(objectMapper.readTree(second.get(15, TimeUnit.SECONDS))
                    .path("data").path("outcome").asText()).isEqualTo("NOT_OPEN");
        } finally {
            finishCoordination.countDown();
            executor.shutdownNow();
        }

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance_event_dead_letter_replay_attempt", Integer.class)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance where employee_id = 1 and attendance_date = ?",
                Integer.class, DATE)).isEqualTo(1);
    }

    @Test
    void exactReplayFailsClosedWhenBackendCoordinationCannotBeAcquired() throws Exception {
        doThrow(new LeaveStatusVerificationException())
                .when(coordinationClient).claimApprovedLeave(anyLong(), anyString(), anyString());
        AttendanceEventDeadLetter deadLetter = createDeadLetter(7, 1);

        mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/{id}/replay",
                                deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(replayRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("LEAVE_STATUS_UNVERIFIED"))
                .andExpect(jsonPath("$.data.failureCode").value("BACKEND_COORDINATION_FAILED"));

        assertThat(jdbcTemplate.queryForObject("select count(*) from attendance", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "select status from attendance_event_dead_letter where dead_letter_id = ?",
                String.class, deadLetter.getDeadLetterId())).isEqualTo(AttendanceEventDeadLetter.OPEN);
    }

    @Test
    void recordsProcessorFailureWithoutResolvingDeadLetter() throws Exception {
        AttendanceEventDeadLetter deadLetter = createDeadLetter(7, 404);

        mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/{id}/replay", deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(replayRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("PROCESSING_FAILED"))
                .andExpect(jsonPath("$.data.failureCode").value("DATABASE_FAILURE"));

        assertThat(jdbcTemplate.queryForObject(
                "select status from attendance_event_dead_letter where dead_letter_id = ?",
                String.class, deadLetter.getDeadLetterId())).isEqualTo(AttendanceEventDeadLetter.OPEN);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance", Integer.class)).isZero();
    }

    @Test
    void backendCoordinationRejectsNonApprovedSuccessorBeforeProcessing() throws Exception {
        doThrow(new LeaveStatusVerificationException())
                .when(coordinationClient).claimApprovedLeave(anyLong(), anyString(), anyString());
        AttendanceEventDeadLetter rejectedLeave = createDeadLetter(6, 1);
        String rejectedAttemptId = proposeSuccessor(rejectedLeave);

        mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/replay-attempts/{id}/approve",
                                rejectedAttemptId)
                        .header("Authorization", "Bearer ADMIN:12")
                        .contentType("application/json")
                        .content(approvalRequest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("LEAVE_STATUS_UNVERIFIED"))
                .andExpect(jsonPath("$.data.approvedByUserId").value(12));

        AttendanceEventDeadLetter cancelledLeave = createDeadLetter(6, 1);
        String cancelledAttemptId = proposeSuccessor(cancelledLeave);
        mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/replay-attempts/{id}/approve",
                                cancelledAttemptId)
                        .header("Authorization", "Bearer ADMIN:13")
                        .contentType("application/json")
                        .content(approvalRequest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("LEAVE_STATUS_UNVERIFIED"));

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance_event_dead_letter_replay_attempt "
                        + "where outcome = 'LEAVE_STATUS_UNVERIFIED'", Integer.class)).isEqualTo(2);
    }

    @Test
    void failsClosedAndAuditsWhenLeaveStatusBackendIsUnavailable() throws Exception {
        doThrow(new LeaveStatusVerificationException())
                .when(coordinationClient).claimApprovedLeave(anyLong(), anyString(), anyString());
        AttendanceEventDeadLetter deadLetter = createDeadLetter(6, 1);
        String attemptId = proposeSuccessor(deadLetter);

        mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/replay-attempts/{id}/approve", attemptId)
                        .header("Authorization", "Bearer ADMIN:12")
                        .contentType("application/json")
                        .content(approvalRequest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("LEAVE_STATUS_UNVERIFIED"))
                .andExpect(jsonPath("$.data.failureCode").value("BACKEND_COORDINATION_FAILED"));

        assertThat(jdbcTemplate.queryForObject(
                "select status from attendance_event_dead_letter where dead_letter_id = ?",
                String.class, deadLetter.getDeadLetterId())).isEqualTo(AttendanceEventDeadLetter.OPEN);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance", Integer.class)).isZero();
    }

    @Test
    void releasesUncommittedCrashForASeparateNormalReplayRequest() throws Exception {
        AttendanceEventDeadLetter deadLetter = createDeadLetter(7, 1);
        AttendanceEventDeadLetterReplayAttempt attempt = seedStrandedReplay(deadLetter);
        when(coordinationClient.findActiveClaim(100L, "Bearer ADMIN:11"))
                .thenReturn(java.util.Optional.of(attempt.getReplayAttemptId()));

        mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/{id}/recover",
                                deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(recoveryRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("RELEASED_FOR_RETRY"))
                .andExpect(jsonPath("$.data.checkedEventId").value(deadLetter.getEventId()));

        assertThat(attemptRepository.findById(attempt.getReplayAttemptId()).orElseThrow().getOutcome())
                .isEqualTo("RECOVERY_RELEASED");
        assertThat(deadLetterRepository.findById(deadLetter.getDeadLetterId()).orElseThrow().getStatus())
                .isEqualTo(AttendanceEventDeadLetter.OPEN);

        mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/{id}/replay",
                                deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(replayRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("PROCESSED"));
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance where employee_id = 1 and attendance_date = ?",
                Integer.class, DATE)).isEqualTo(1);
        assertThat(recoveryRepository.count()).isEqualTo(1);
        verify(coordinationClient).releaseClaim(
                100L, attempt.getReplayAttemptId(), "Bearer ADMIN:11");
    }

    @Test
    void recoversCommittedCrashFromMatchingProcessedInboxWithoutReplaying() throws Exception {
        AttendanceEventDeadLetter deadLetter = createDeadLetter(7, 1);
        AttendanceEventDeadLetterReplayAttempt attempt = seedStrandedReplay(deadLetter);
        when(coordinationClient.findActiveClaim(100L, "Bearer ADMIN:11"))
                .thenReturn(java.util.Optional.of(attempt.getReplayAttemptId()));
        LeaveApprovedEvent event = objectMapper.readValue(
                deadLetter.getRawPayload(), LeaveApprovedEvent.class);
        AttendanceEventInbox inbox = AttendanceEventInbox.create(
                event, deadLetter.getPayloadSha256());
        inbox.markProcessed(LocalDateTime.now());
        inboxRepository.saveAndFlush(inbox);
        jdbcTemplate.update(
                "insert into attendance (employee_id, attendance_date, status) values (?, ?, 'ON_LEAVE')",
                1L, DATE);

        mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/{id}/recover",
                                deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(recoveryRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("RECOVERED_PROCESSED"))
                .andExpect(jsonPath("$.data.originalInboxStatus").value("PROCESSED"));

        assertThat(attemptRepository.findById(attempt.getReplayAttemptId()).orElseThrow().getOutcome())
                .isEqualTo("RECOVERED_ORIGINAL_PROCESSED");
        assertThat(deadLetterRepository.findById(deadLetter.getDeadLetterId()).orElseThrow().getStatus())
                .isEqualTo(AttendanceEventDeadLetter.RESOLVED);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance where employee_id = 1 and attendance_date = ?",
                Integer.class, DATE)).isEqualTo(1);
        verify(coordinationClient).releaseClaim(
                100L, attempt.getReplayAttemptId(), "Bearer ADMIN:11");
    }

    @Test
    void staleEventRequiresSeparateApprovalAndUsesFreshSuccessorIdentity() throws Exception {
        AttendanceEventDeadLetter deadLetter = createDeadLetter(6, 1);
        String proposalRequestId = UUID.randomUUID().toString();
        String proposal = replayRequest(proposalRequestId, deadLetter.getPayloadSha256());

        String proposalResponse = mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/{id}/successors", deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(proposal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("PENDING_APPROVAL"))
                .andReturn().getResponse().getContentAsString();
        String attemptId = objectMapper.readTree(proposalResponse)
                .path("data").path("replayAttemptId").asText();

        mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/replay-attempts/{id}/approve", attemptId)
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                                .content(approvalRequest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("REJECTED_SELF_APPROVAL"));
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance", Integer.class)).isZero();

        String secondProposalResponse = mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/{id}/successors", deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(replayRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("PENDING_APPROVAL"))
                .andReturn().getResponse().getContentAsString();
        attemptId = objectMapper.readTree(secondProposalResponse)
                .path("data").path("replayAttemptId").asText();

        mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/replay-attempts/{id}/approve", attemptId)
                        .header("Authorization", "Bearer ADMIN:12")
                        .contentType("application/json")
                        .content(approvalRequest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("SUCCESSOR_PROCESSED"))
                .andExpect(jsonPath("$.data.approvedByUserId").value(12));

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from attendance where employee_id = 1 and attendance_date = ?",
                Integer.class, DATE)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "select status from attendance_event_dead_letter where dead_letter_id = ?",
                String.class, deadLetter.getDeadLetterId())).isEqualTo(AttendanceEventDeadLetter.SUPERSEDED);
        assertThat(jdbcTemplate.queryForObject(
                "select replay_event_id from attendance_event_dead_letter_replay_attempt where replay_attempt_id = ?",
                String.class, attemptId)).isNotEqualTo(deadLetter.getEventId());
    }

    private AttendanceEventDeadLetter createDeadLetter(long epoch, long employeeId) throws Exception {
        LeaveApprovedEvent event = new LeaveApprovedEvent(
                LeaveApprovedEvent.SUPPORTED_SCHEMA_VERSION,
                UUID.randomUUID().toString(),
                LeaveApprovedEvent.EVENT_TYPE,
                epoch,
                100L,
                employeeId,
                DATE,
                DATE,
                LocalDateTime.of(2025, 2, 9, 12, 0));
        String payload = objectMapper.writeValueAsString(event);
        return deadLetterRepository.saveAndFlush(AttendanceEventDeadLetter.create(
                event.eventId(), TOPIC, 0, sourceOffset.incrementAndGet(),
                PayloadSha256.of(payload), payload, "TEST_FAILURE", 1));
    }

    private String replayRequest(String requestId, String payloadSha256) throws Exception {
        return objectMapper.writeValueAsString(new ReplayRequest(requestId, payloadSha256, "operator test"));
    }

    private String approvalRequest() throws Exception {
        return objectMapper.writeValueAsString(
                new ApprovalRequest(UUID.randomUUID().toString(), "independent approval"));
    }

    private String recoveryRequest(String requestId, String payloadSha256) throws Exception {
        return objectMapper.writeValueAsString(
                new RecoveryRequest(requestId, payloadSha256, "recover after process interruption"));
    }

    private String proposeSuccessor(AttendanceEventDeadLetter deadLetter) throws Exception {
        String response = mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/{id}/successors",
                                deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(replayRequest(UUID.randomUUID().toString(), deadLetter.getPayloadSha256())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("replayAttemptId").asText();
    }

    private AttendanceEventDeadLetterReplayAttempt seedStrandedReplay(
            AttendanceEventDeadLetter deadLetter) {
        deadLetter.markReplaying();
        deadLetterRepository.saveAndFlush(deadLetter);
        AttendanceEventDeadLetterReplayAttempt attempt =
                AttendanceEventDeadLetterReplayAttempt.create(
                        deadLetter,
                        UUID.randomUUID().toString(),
                        AttendanceEventDeadLetterReplayAttempt.REPLAY,
                        deadLetter.getEventId(),
                        deadLetter.getPayloadSha256(),
                        null,
                        new AttendanceEventDeadLetterReplayAttempt.AttendancePrincipalSnapshot(
                                11L, "operator-11"),
                        "simulated process crash",
                        AttendanceEventDeadLetterReplayAttempt.IN_PROGRESS);
        return attemptRepository.saveAndFlush(attempt);
    }

    private String replayAtSameTime(
            AttendanceEventDeadLetter deadLetter,
            String request,
            CountDownLatch start) throws Exception {
        start.await();
        return mockMvc.perform(post(
                                "/api/admin/attendance-dead-letters/{id}/replay", deadLetter.getDeadLetterId())
                        .header("Authorization", "Bearer ADMIN:11")
                        .contentType("application/json")
                        .content(request))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private record ReplayRequest(String requestId, String expectedPayloadSha256, String reason) {
    }

    private record ApprovalRequest(String approvalRequestId, String reason) {
    }

    private record RecoveryRequest(
            String requestId,
            String expectedPayloadSha256,
            String reason) {
    }
}
