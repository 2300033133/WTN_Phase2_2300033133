package com.payroll.userservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.userservice.dto.CreateUserAccountRequest;
import com.payroll.userservice.dto.UserAccountResponse;
import com.payroll.userservice.entity.UserAccount;
import com.payroll.userservice.mapper.UserAccountMapper;
import com.payroll.userservice.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserAccountServiceTest {

    private final UserAccountRepository userRepository = mock(UserAccountRepository.class);
    private final UserAccountMapper mapper = new UserAccountMapper();
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void lookupByUsernameMapsUserToResponseDto() {
        UserAccount user = existingUser();
        when(userRepository.findByUsername("payrolluser")).thenReturn(Optional.of(user));

        UserAccountResponse response = service(false).findByUsername("payrolluser");

        assertEquals(42L, response.userId());
        assertEquals("payrolluser", response.username());
        assertEquals(17L, response.employeeId());
        assertEquals("EMPLOYEE", response.role());
    }

    @Test
    void lookupByIdAndEmployeeIdUseExistingUserRows() {
        UserAccount user = existingUser();
        when(userRepository.findById(42L)).thenReturn(Optional.of(user));
        when(userRepository.findByEmployeeId(17L)).thenReturn(Optional.of(user));

        assertEquals(42L, service(false).findById(42L).userId());
        assertEquals(42L, service(false).findByEmployeeId(17L).userId());
    }

    @Test
    void responseDoesNotSerializePasswordHashOrPasswordResetData() throws Exception {
        UserAccountResponse response = mapper.toResponse(existingUser());

        String json = new ObjectMapper().findAndRegisterModules().writeValueAsString(response);

        assertFalse(json.contains("encoded-secret-hash"));
        assertFalse(json.contains("sensitive-reset-token"));
        assertFalse(json.contains("password"));
        assertFalse(json.contains("resetToken"));
    }

    @Test
    void createRequestStringDoesNotRevealPassword() {
        assertFalse(createRequest().toString().contains("StrongPass1!"));
    }

    @Test
    void accountWritesRemainDisabledByDefaultAndDoNotPersist() {
        assertThrows(AccessDeniedException.class, () -> service(false).create(createRequest()));

        verify(userRepository, never()).save(any(UserAccount.class));
    }

    @Test
    void explicitlyEnabledAdminWriteHashesPasswordAndReturnsOnlyDto() throws Exception {
        when(userRepository.existsByUsername("newuser")).thenReturn(false);
        when(userRepository.existsByEmail("newuser@example.com")).thenReturn(false);
        when(userRepository.save(any(UserAccount.class))).thenAnswer(invocation -> {
            UserAccount user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 100L);
            return user;
        });

        UserAccountResponse response = service(true).create(createRequest());
        String json = new ObjectMapper().findAndRegisterModules().writeValueAsString(response);

        assertEquals(100L, response.userId());
        assertTrue(passwordEncoder.matches("StrongPass1!", savedPassword()));
        assertFalse(json.contains("StrongPass1!"));
        assertFalse(json.contains("password"));
        assertFalse(json.contains("resetToken"));
    }

    private UserAccountService service(boolean writesEnabled) {
        return new UserAccountService(userRepository, mapper, passwordEncoder, writesEnabled);
    }

    private UserAccount existingUser() {
        UserAccount user = new UserAccount();
        user.setUsername("payrolluser");
        user.setEmail("payrolluser@example.com");
        user.setPassword("encoded-secret-hash");
        user.setRole("EMPLOYEE");
        user.setEnabled(true);
        user.setEmployeeId(17L);
        ReflectionTestUtils.setField(user, "id", 42L);
        ReflectionTestUtils.setField(user, "resetToken", "sensitive-reset-token");
        ReflectionTestUtils.setField(user, "resetTokenExpiry", LocalDateTime.now().plusMinutes(30));
        ReflectionTestUtils.setField(user, "createdAt", LocalDateTime.now());
        ReflectionTestUtils.setField(user, "updatedAt", LocalDateTime.now());
        return user;
    }

    private CreateUserAccountRequest createRequest() {
        return new CreateUserAccountRequest(
                "newuser",
                "newuser@example.com",
                "StrongPass1!",
                "EMPLOYEE",
                null);
    }

    private String savedPassword() {
        var captor = org.mockito.ArgumentCaptor.forClass(UserAccount.class);
        verify(userRepository).save(captor.capture());
        return captor.getValue().getPassword();
    }
}
