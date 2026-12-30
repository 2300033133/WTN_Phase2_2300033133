package com.payroll.employee.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payroll.employee.dto.EmployeeChangeEvent;
import com.payroll.employee.entity.EmployeeChangeOutbox;
import com.payroll.employee.repository.EmployeeChangeOutboxRepository;
import com.payroll.employee.service.EmployeeOutboxService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmployeeOutboxServiceTest {

    @Test
    void recordsVersionedEmployeeEventInOutbox() throws Exception {
        EmployeeChangeOutboxRepository repository = mock(EmployeeChangeOutboxRepository.class);
        when(repository.save(any(EmployeeChangeOutbox.class))).thenAnswer(invocation -> invocation.getArgument(0));
        EmployeeOutboxService service = new EmployeeOutboxService(repository, new ObjectMapper());

        service.recordEmployeeChange(42L, EmployeeChangeEvent.CREATED);

        var captor = org.mockito.ArgumentCaptor.forClass(EmployeeChangeOutbox.class);
        verify(repository).save(captor.capture());
        EmployeeChangeOutbox outbox = captor.getValue();
        EmployeeChangeEvent event = new ObjectMapper().readValue(outbox.getPayload(), EmployeeChangeEvent.class);
        assertEquals(outbox.getEventId(), event.eventId());
        assertEquals(42L, event.employeeId());
        assertEquals(EmployeeChangeEvent.CREATED, event.eventType());
        assertEquals(EmployeeChangeEvent.VERSION, event.eventVersion());
    }
}
