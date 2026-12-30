package com.payroll.notification.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@AutoConfigureTestDatabase(replace = Replace.ANY)
class NotificationDeliveryRepositoryTest {

    @Autowired
    private NotificationDeliveryRepository repository;

    @Test
    void eventIdIsDurableUniquePrimaryKey() {
        repository.saveAndFlush(delivery());
        repository.flush();

        assertTrue(repository.existsById("payroll-generated-v1-52"));
        assertThrows(DataIntegrityViolationException.class, () -> repository.saveAndFlush(delivery()));
    }

    private NotificationDelivery delivery() {
        return NotificationDelivery.builder()
                .eventId("payroll-generated-v1-52")
                .payrollId(52L)
                .employeeId(17L)
                .status(NotificationDelivery.DeliveryStatus.DRY_RUN)
                .processedAt(Instant.now())
                .build();
    }
}
