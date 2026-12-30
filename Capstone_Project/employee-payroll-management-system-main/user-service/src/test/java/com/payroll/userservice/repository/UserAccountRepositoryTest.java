package com.payroll.userservice.repository;

import com.payroll.userservice.entity.UserAccount;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
class UserAccountRepositoryTest {

    @Autowired
    private UserAccountRepository userRepository;

    @Test
    void mapsExistingUsersTableColumnsAndSupportsRequiredLookups() {
        UserAccount user = new UserAccount();
        user.setUsername("payrolluser");
        user.setEmail("payrolluser@example.com");
        user.setPassword("existing-bcrypt-hash");
        user.setRole("EMPLOYEE");
        user.setEnabled(false);
        user.setEmployeeId(17L);
        ReflectionTestUtils.setField(user, "resetToken", "existing-reset-token");

        UserAccount saved = userRepository.saveAndFlush(user);

        assertTrue(userRepository.findByUsername("payrolluser").isPresent());
        assertEquals(saved.getId(), userRepository.findById(saved.getId()).orElseThrow().getId());
        assertEquals(saved.getId(), userRepository.findByEmployeeId(17L).orElseThrow().getId());
        assertEquals("existing-bcrypt-hash", saved.getPassword());
        assertEquals("existing-reset-token", saved.getResetToken());
        assertEquals(false, saved.isEnabled());
    }
}
