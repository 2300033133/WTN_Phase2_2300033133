package com.payroll.security;

import com.payroll.entity.AttendanceOwnerMode;
import com.payroll.entity.AttendanceOwnershipAudit;
import com.payroll.entity.AttendanceOwnershipEpoch;
import com.payroll.entity.Employee;
import com.payroll.entity.RoleName;
import com.payroll.entity.User;
import com.payroll.exception.BadRequestException;
import com.payroll.mapper.AttendanceMapper;
import com.payroll.repository.AttendanceOwnershipAuditRepository;
import com.payroll.repository.AttendanceOwnershipEpochRepository;
import com.payroll.repository.AttendanceRepository;
import com.payroll.repository.EmployeeRepository;
import com.payroll.service.impl.AttendanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:attendance-ownership-fence-tests;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({AttendanceOwnershipService.class, AttendanceServiceImpl.class, AttendanceMapper.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AttendanceOwnershipFenceTransactionTest {

    @Autowired
    private AttendanceOwnershipEpochRepository ownershipRepository;
    @SpyBean
    private AttendanceOwnershipAuditRepository auditRepository;
    @Autowired
    private AttendanceOwnershipService ownershipService;
    @Autowired
    private AttendanceServiceImpl attendanceService;
    @Autowired
    private AttendanceRepository attendanceRepository;
    @Autowired
    private EmployeeRepository employeeRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private Long employeeId;
    private Long operatorUserId;
    private String operatorUsername;

    @BeforeEach
    void prepareDatabase() {
        operatorUserId = UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
        if (operatorUserId == 0) {
            operatorUserId = 1L;
        }
        operatorUsername = "admin-" + UUID.randomUUID();
        inTransaction(() -> {
            attendanceRepository.deleteAllInBatch();
            employeeRepository.deleteAllInBatch();
            ownershipRepository.deleteAllInBatch();

            Employee employee = employeeRepository.saveAndFlush(Employee.builder()
                    .employeeCode("T-" + UUID.randomUUID().toString().substring(0, 12))
                    .firstName("Test")
                    .lastName("Worker")
                    .email(UUID.randomUUID() + "@example.test")
                    .build());
            employeeId = employee.getId();

            AttendanceOwnershipEpoch state = new AttendanceOwnershipEpoch();
            state.setSingletonId(1);
            state.setOwnerMode(AttendanceOwnerMode.LEGACY);
            state.setActiveEpoch(1L);
            ownershipRepository.saveAndFlush(state);
        });
    }

    @Test
    void writeFirstCommitsBeforeOwnershipTransition() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch writeComplete = new CountDownLatch(1);
        CountDownLatch releaseWrite = new CountDownLatch(1);
        CountDownLatch transitionStarted = new CountDownLatch(1);
        try {
            Future<?> write = executor.submit(() -> inTransaction(() -> {
                attendanceService.checkIn(employeeId);
                writeComplete.countDown();
                await(releaseWrite);
            }));
            assertTrue(writeComplete.await(10, TimeUnit.SECONDS));

            Future<?> transition = executor.submit(() -> {
                transitionStarted.countDown();
                inTransaction(() -> asAdmin(() -> {
                    ownershipService.transitionLegacyToAttendanceService(1L);
                    return null;
                }));
            });
            assertTrue(transitionStarted.await(10, TimeUnit.SECONDS));
            assertThrows(TimeoutException.class, () -> transition.get(250, TimeUnit.MILLISECONDS));

            releaseWrite.countDown();
            write.get(10, TimeUnit.SECONDS);
            transition.get(10, TimeUnit.SECONDS);

            assertEquals(1, attendanceRepository.count());
            assertCurrentOwner(AttendanceOwnerMode.ATTENDANCE_SERVICE, 2L);
            assertEquals(1, auditsForOperator().size());
        } finally {
            releaseWrite.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void transitionFirstCommitsBeforeBackendWriteIsRejected() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ownershipChanged = new CountDownLatch(1);
        CountDownLatch releaseTransition = new CountDownLatch(1);
        CountDownLatch writeStarted = new CountDownLatch(1);
        try {
            Future<?> transition = executor.submit(() -> inTransaction(() -> {
                asAdmin(() -> {
                    ownershipService.transitionLegacyToAttendanceService(1L);
                    return null;
                });
                ownershipChanged.countDown();
                await(releaseTransition);
            }));
            assertTrue(ownershipChanged.await(10, TimeUnit.SECONDS));

            Future<?> write = executor.submit(() -> {
                writeStarted.countDown();
                inTransaction(() -> attendanceService.checkIn(employeeId));
            });
            assertTrue(writeStarted.await(10, TimeUnit.SECONDS));
            assertThrows(TimeoutException.class, () -> write.get(250, TimeUnit.MILLISECONDS));

            releaseTransition.countDown();
            transition.get(10, TimeUnit.SECONDS);
            ExecutionException failure = assertThrows(
                    ExecutionException.class,
                    () -> write.get(10, TimeUnit.SECONDS));

            assertInstanceOf(BadRequestException.class, failure.getCause());
            assertEquals(0, attendanceRepository.count());
            assertCurrentOwner(AttendanceOwnerMode.ATTENDANCE_SERVICE, 2L);
            assertEquals(1, auditsForOperator().size());
        } finally {
            releaseTransition.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void successfulTransitionPersistsCompleteAuditRecord() {
        AttendanceOwnershipAudit audit =
                asAdmin(() -> ownershipService.transitionLegacyToAttendanceService(1L));

        assertCurrentOwner(AttendanceOwnerMode.ATTENDANCE_SERVICE, 2L);
        assertEquals(operatorUserId, audit.getOperatorUserId());
        assertEquals(operatorUsername, audit.getOperatorUsername());
        assertEquals(AttendanceOwnerMode.LEGACY, audit.getPreviousOwner());
        assertEquals(1L, audit.getPreviousEpoch());
        assertEquals(AttendanceOwnerMode.ATTENDANCE_SERVICE, audit.getNewOwner());
        assertEquals(2L, audit.getNewEpoch());
        assertTrue(audit.getTransitionedAt() != null);

        var persistedAudit = auditsForOperator();
        assertEquals(1, persistedAudit.size());
        AttendanceOwnershipAudit persisted = persistedAudit.get(0);
        assertEquals(audit.getId(), persisted.getId());
        assertEquals(operatorUserId, persisted.getOperatorUserId());
        assertEquals(operatorUsername, persisted.getOperatorUsername());
        assertEquals(AttendanceOwnerMode.LEGACY, persisted.getPreviousOwner());
        assertEquals(1L, persisted.getPreviousEpoch());
        assertEquals(AttendanceOwnerMode.ATTENDANCE_SERVICE, persisted.getNewOwner());
        assertEquals(2L, persisted.getNewEpoch());
        assertTrue(persisted.getTransitionedAt() != null);
    }

    @Test
    void staleEpochIsRejectedWithoutChangingOwnershipOrWritingAudit() {
        assertThrows(BadRequestException.class,
                () -> asAdmin(() -> ownershipService.transitionLegacyToAttendanceService(2L)));

        assertCurrentOwner(AttendanceOwnerMode.LEGACY, 1L);
        assertTrue(auditsForOperator().isEmpty());
    }

    @Test
    void repeatedTransitionIsRejectedWithoutIncrementingEpochAgain() {
        asAdmin(() -> ownershipService.transitionLegacyToAttendanceService(1L));

        assertThrows(BadRequestException.class,
                () -> asAdmin(() -> ownershipService.transitionLegacyToAttendanceService(1L)));

        assertCurrentOwner(AttendanceOwnerMode.ATTENDANCE_SERVICE, 2L);
        assertEquals(1, auditsForOperator().size());
    }

    @Test
    void auditWriteFailureRollsBackOwnershipChange() {
        doThrow(new org.springframework.dao.DataIntegrityViolationException("simulated audit insert failure"))
                .when(auditRepository).save(any(AttendanceOwnershipAudit.class));

        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> asAdmin(() -> ownershipService.transitionLegacyToAttendanceService(1L)));

        assertCurrentOwner(AttendanceOwnerMode.LEGACY, 1L);
        assertTrue(auditsForOperator().isEmpty());
    }

    private void assertCurrentOwner(AttendanceOwnerMode expectedOwner, long expectedEpoch) {
        AttendanceOwnershipEpoch state = ownershipRepository.findById(1)
                .orElseThrow();
        assertEquals(expectedOwner, state.getOwnerMode());
        assertEquals(expectedEpoch, state.getActiveEpoch());
    }

    private java.util.List<AttendanceOwnershipAudit> auditsForOperator() {
        return auditRepository.findAll().stream()
                .filter(audit -> operatorUserId.equals(audit.getOperatorUserId()))
                .toList();
    }

    private void inTransaction(Runnable action) {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transaction.executeWithoutResult(status -> action.run());
    }

    private <T> T asAdmin(Supplier<T> action) {
        User admin = User.builder()
                .id(operatorUserId)
                .username(operatorUsername)
                .password("not-used")
                .role(RoleName.ADMIN)
                .enabled(true)
                .build();
        CustomUserDetails principal = new CustomUserDetails(admin);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(context);
        try {
            return action.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for transaction coordination");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while coordinating test transactions", exception);
        }
    }
}
