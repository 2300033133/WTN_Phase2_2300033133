package com.payroll.controller;

import com.payroll.dto.request.SalaryStructureRequest;
import com.payroll.dto.response.ApiResponse;
import com.payroll.dto.response.SalaryStructureResponse;
import com.payroll.service.SalaryStructureService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/salary-structures")
@RequiredArgsConstructor
@Tag(name = "Salary Structures")
public class SalaryStructureController {

    private final SalaryStructureService salaryStructureService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public ResponseEntity<ApiResponse<SalaryStructureResponse>> create(
            @Valid @RequestBody SalaryStructureRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                "Salary structure saved successfully", salaryStructureService.create(request)));
    }

    @GetMapping("/employee/{employeeId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR')")
    public ResponseEntity<ApiResponse<List<SalaryStructureResponse>>> getHistory(@PathVariable Long employeeId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Salary structure history retrieved successfully", salaryStructureService.getHistory(employeeId)));
    }
}
