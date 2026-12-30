package com.payroll.controller;

import com.payroll.dto.request.AttendanceReplayCoordinationRequest;
import com.payroll.dto.response.AttendanceReplayCoordinationResponse;
import com.payroll.security.AuthContextService;
import com.payroll.security.EmployeeAuthContextResponse;
import com.payroll.service.LeaveAttendanceReplayCoordinationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InternalAttendanceReplayCoordinationControllerTest {

    @Mock
    private AuthContextService authContextService;

    @Mock
    private LeaveAttendanceReplayCoordinationService coordinationService;

    @InjectMocks
    private InternalAttendanceReplayCoordinationController controller;

    @Test
    void requiresTheInternalTokenAndClaimsAnApprovedLeaveForAnAdmin() {
        String attemptId = "7f28a194-0a7e-41a2-8fd5-6d3ce6cdce3e";
        var operator = new EmployeeAuthContextResponse(91L, "admin-91", "ADMIN", true, null);
        var coordination = new AttendanceReplayCoordinationResponse(42L, attemptId, "ACTIVE");
        when(authContextService.getCurrentAttendanceContext("test-internal-token")).thenReturn(operator);
        when(coordinationService.claimApprovedLeave(42L, attemptId, operator)).thenReturn(coordination);

        var response = controller.claim(
                42L,
                new AttendanceReplayCoordinationRequest(attemptId),
                "test-internal-token");

        verify(authContextService).getCurrentAttendanceContext("test-internal-token");
        assertThat(response.getData()).isEqualTo(coordination);
    }
}
