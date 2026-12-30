package com.payroll.controller;

import com.payroll.dto.request.AttendanceOwnershipTransitionRequest;
import com.payroll.dto.response.ApiResponse;
import com.payroll.dto.response.AttendanceOwnershipTransitionResponse;
import com.payroll.entity.AttendanceOwnershipAudit;
import com.payroll.security.AttendanceOwnershipService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/attendance-ownership")
@RequiredArgsConstructor
public class AttendanceOwnershipController {

    private final AttendanceOwnershipService ownershipService;

    @PostMapping("/transition-to-attendance-service")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AttendanceOwnershipTransitionResponse>> transitionToAttendanceService(
            @Valid @RequestBody AttendanceOwnershipTransitionRequest request) {
        AttendanceOwnershipAudit audit =
                ownershipService.transitionLegacyToAttendanceService(request.expectedEpoch());
        var response = new AttendanceOwnershipTransitionResponse(
                audit.getPreviousOwner(),
                audit.getPreviousEpoch(),
                audit.getNewOwner(),
                audit.getNewEpoch(),
                audit.getTransitionedAt());
        return ResponseEntity.ok(ApiResponse.success("Attendance ownership transitioned", response));
    }
}
