package com.payroll.controller;

import com.payroll.dto.request.AttendanceReplayCoordinationRequest;
import com.payroll.dto.response.ApiResponse;
import com.payroll.dto.response.AttendanceReplayCoordinationResponse;
import com.payroll.security.AuthContextService;
import com.payroll.service.LeaveAttendanceReplayCoordinationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/attendance/leaves/{leaveId}/replay-coordination")
@RequiredArgsConstructor
public class InternalAttendanceReplayCoordinationController {

    private final AuthContextService authContextService;
    private final LeaveAttendanceReplayCoordinationService coordinationService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<AttendanceReplayCoordinationResponse> claim(
            @PathVariable Long leaveId,
            @Valid @RequestBody AttendanceReplayCoordinationRequest request,
            @RequestHeader(value = "X-Internal-Service-Token", required = false) String serviceToken) {
        return ApiResponse.success(
                "Attendance replay coordination claimed",
                coordinationService.claimApprovedLeave(
                        leaveId,
                        request.replayAttemptId(),
                        authContextService.getCurrentAttendanceContext(serviceToken)));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<AttendanceReplayCoordinationResponse> getClaim(
            @PathVariable Long leaveId,
            @RequestHeader(value = "X-Internal-Service-Token", required = false) String serviceToken) {
        authContextService.getCurrentAttendanceContext(serviceToken);
        return ApiResponse.success("Attendance replay coordination retrieved",
                coordinationService.getActiveClaim(leaveId));
    }

    @DeleteMapping("/{replayAttemptId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<AttendanceReplayCoordinationResponse> release(
            @PathVariable Long leaveId,
            @PathVariable String replayAttemptId,
            @RequestHeader(value = "X-Internal-Service-Token", required = false) String serviceToken) {
        authContextService.getCurrentAttendanceContext(serviceToken);
        return ApiResponse.success("Attendance replay coordination released",
                coordinationService.releaseClaim(leaveId, replayAttemptId));
    }
}
