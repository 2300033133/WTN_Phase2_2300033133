package com.payroll.security;

import com.payroll.entity.AttendanceOwnerMode;
import com.payroll.entity.AttendanceOwnershipAudit;
import com.payroll.entity.AttendanceOwnershipEpoch;
import com.payroll.entity.RoleName;
import com.payroll.entity.User;
import com.payroll.repository.AttendanceOwnershipAuditRepository;
import com.payroll.repository.AttendanceOwnershipEpochRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = AttendanceOwnershipServiceSecurityTest.TestConfiguration.class)
class AttendanceOwnershipServiceSecurityTest {

    @Autowired
    private AttendanceOwnershipService ownershipService;

    @Autowired
    private AttendanceOwnershipEpochRepository ownershipRepository;

    @Autowired
    private AttendanceOwnershipAuditRepository auditRepository;

    @BeforeEach
    void ownershipServiceIsSpringProxied() {
        assertTrue(AopUtils.isAopProxy(ownershipService));
        clearInvocations(ownershipRepository, auditRepository);
    }

    @Test
    @WithMockUser(roles = "HR")
    void hrCannotInvokeTransitionDirectly() {
        assertThrows(AccessDeniedException.class,
                () -> ownershipService.transitionLegacyToAttendanceService(1L));

        verifyNoInteractions(ownershipRepository, auditRepository);
    }

    @Test
    @WithAnonymousUser
    void unauthenticatedCallerCannotInvokeTransitionDirectly() {
        assertThrows(AccessDeniedException.class,
                () -> ownershipService.transitionLegacyToAttendanceService(1L));

        verifyNoInteractions(ownershipRepository, auditRepository);
    }

    @Test
    void adminCanInvokeTransitionDirectly() {
        AttendanceOwnershipEpoch state = new AttendanceOwnershipEpoch();
        state.setSingletonId(1);
        state.setOwnerMode(AttendanceOwnerMode.LEGACY);
        state.setActiveEpoch(1L);
        when(ownershipRepository.findCurrentForUpdate()).thenReturn(Optional.of(state));
        User user = User.builder()
                .id(7L)
                .username("verified-admin")
                .password("not-used")
                .role(RoleName.ADMIN)
                .enabled(true)
                .build();
        CustomUserDetails principal = new CustomUserDetails(user);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(context);

        try {
            ownershipService.transitionLegacyToAttendanceService(1L);
        } finally {
            SecurityContextHolder.clearContext();
        }

        verify(ownershipRepository).findCurrentForUpdate();
        var auditCaptor = org.mockito.ArgumentCaptor.forClass(AttendanceOwnershipAudit.class);
        verify(auditRepository).save(auditCaptor.capture());
        assertEquals(7L, auditCaptor.getValue().getOperatorUserId());
        assertEquals("verified-admin", auditCaptor.getValue().getOperatorUsername());
    }

    @Configuration
    @EnableMethodSecurity
    @Import(AttendanceOwnershipService.class)
    static class TestConfiguration {

        @Bean
        AttendanceOwnershipEpochRepository ownershipRepository() {
            return mock(AttendanceOwnershipEpochRepository.class);
        }

        @Bean
        AttendanceOwnershipAuditRepository auditRepository() {
            return mock(AttendanceOwnershipAuditRepository.class);
        }
    }
}
