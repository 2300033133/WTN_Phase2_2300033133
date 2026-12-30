package com.payroll.attendance.controller;

import com.payroll.attendance.dto.ApiResponse;
import com.payroll.attendance.dto.DeadLetterDetailResponse;
import com.payroll.attendance.dto.DeadLetterRecoveryRequest;
import com.payroll.attendance.dto.DeadLetterRecoveryResponse;
import com.payroll.attendance.dto.DeadLetterReplayAttemptResponse;
import com.payroll.attendance.dto.DeadLetterReplayRequest;
import com.payroll.attendance.dto.DeadLetterSuccessorApprovalRequest;
import com.payroll.attendance.dto.DeadLetterSuccessorRequest;
import com.payroll.attendance.dto.DeadLetterSummaryResponse;
import com.payroll.attendance.dto.PageResponse;
import com.payroll.attendance.security.AttendancePrincipal;
import com.payroll.attendance.service.AttendanceEventDeadLetterReplayService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/attendance-dead-letters")
@RequiredArgsConstructor
@Validated
public class AttendanceDeadLetterReplayController {

    private final AttendanceEventDeadLetterReplayService replayService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<PageResponse<DeadLetterSummaryResponse>> getOpenDeadLetters(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success("Open dead-letter records retrieved",
                PageResponse.from(replayService.findOpen(PageRequest.of(
                        page, size, Sort.by(Sort.Direction.ASC, "createdAt")))));
    }

    @GetMapping("/{deadLetterId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<DeadLetterDetailResponse> getDeadLetter(
            @PathVariable String deadLetterId) {
        return ApiResponse.success("Dead-letter record retrieved",
                replayService.getDeadLetter(deadLetterId));
    }

    @PostMapping("/{deadLetterId}/replay")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<DeadLetterReplayAttemptResponse> replay(
            @PathVariable String deadLetterId,
            @Valid @RequestBody DeadLetterReplayRequest request,
            @AuthenticationPrincipal AttendancePrincipal principal,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader) {
        return ApiResponse.success("Replay attempt recorded",
                replayService.replay(deadLetterId, request, principal, authorizationHeader));
    }

    @PostMapping("/{deadLetterId}/recover")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<DeadLetterRecoveryResponse> recover(
            @PathVariable String deadLetterId,
            @Valid @RequestBody DeadLetterRecoveryRequest request,
            @AuthenticationPrincipal AttendancePrincipal principal,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader) {
        return ApiResponse.success("Recovery attempt recorded",
                replayService.recover(deadLetterId, request, principal, authorizationHeader));
    }

    @GetMapping("/recovery-attempts/{recoveryId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<DeadLetterRecoveryResponse> getRecovery(
            @PathVariable String recoveryId) {
        return ApiResponse.success("Recovery attempt retrieved",
                replayService.getRecovery(recoveryId));
    }

    @PostMapping("/{deadLetterId}/successors")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<DeadLetterReplayAttemptResponse> proposeSuccessor(
            @PathVariable String deadLetterId,
            @Valid @RequestBody DeadLetterSuccessorRequest request,
            @AuthenticationPrincipal AttendancePrincipal principal) {
        return ApiResponse.success("Successor event proposal recorded",
                replayService.proposeSuccessor(deadLetterId, request, principal));
    }

    @GetMapping("/replay-attempts/{replayAttemptId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<DeadLetterReplayAttemptResponse> getReplayAttempt(
            @PathVariable String replayAttemptId) {
        return ApiResponse.success("Replay attempt retrieved",
                replayService.getReplayAttempt(replayAttemptId));
    }

    @PostMapping("/replay-attempts/{replayAttemptId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<DeadLetterReplayAttemptResponse> approveSuccessor(
            @PathVariable String replayAttemptId,
            @Valid @RequestBody DeadLetterSuccessorApprovalRequest request,
            @AuthenticationPrincipal AttendancePrincipal principal,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader) {
        return ApiResponse.success("Successor approval recorded",
                replayService.approveSuccessor(
                        replayAttemptId, request, principal, authorizationHeader));
    }
}
