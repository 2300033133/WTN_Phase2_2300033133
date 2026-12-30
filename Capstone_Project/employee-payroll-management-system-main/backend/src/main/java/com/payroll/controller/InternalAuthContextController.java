package com.payroll.controller;

import com.payroll.dto.response.ApiResponse;
import com.payroll.security.AuthContextService;
import com.payroll.security.EmployeeAuthContextResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/auth")
@RequiredArgsConstructor
public class InternalAuthContextController {

    private final AuthContextService authContextService;

    @GetMapping("/context")
    public ApiResponse<EmployeeAuthContextResponse> getAuthContext(
            @RequestHeader(value = "X-Internal-Service-Token", required = false) String serviceToken) {
        return ApiResponse.success("Authentication context retrieved",
                authContextService.getCurrentContext(serviceToken));
    }

    @GetMapping("/department-context")
    public ApiResponse<EmployeeAuthContextResponse> getDepartmentAuthContext(
            @RequestHeader(value = "X-Internal-Service-Token", required = false) String serviceToken) {
        return ApiResponse.success("Authentication context retrieved",
                authContextService.getCurrentDepartmentContext(serviceToken));
    }

    @GetMapping("/attendance-context")
    public ApiResponse<EmployeeAuthContextResponse> getAttendanceAuthContext(
            @RequestHeader(value = "X-Internal-Service-Token", required = false) String serviceToken) {
        return ApiResponse.success("Authentication context retrieved",
                authContextService.getCurrentAttendanceContext(serviceToken));
    }
}
