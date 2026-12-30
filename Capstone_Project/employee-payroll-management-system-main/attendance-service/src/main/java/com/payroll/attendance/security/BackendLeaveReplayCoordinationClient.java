package com.payroll.attendance.security;

import com.payroll.attendance.dto.ApiResponse;
import com.payroll.attendance.dto.BackendReplayCoordinationResponse;
import com.payroll.attendance.exception.LeaveStatusVerificationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;
import java.util.Optional;

@Component
public class BackendLeaveReplayCoordinationClient {

    private final RestClient restClient;
    private final String leaveStatusUrl;
    private final String internalToken;

    public BackendLeaveReplayCoordinationClient(
            RestClient.Builder restClientBuilder,
            @Value("${app.attendance.leave-status-url}") String leaveStatusUrl,
            @Value("${app.attendance.internal-token:}") String internalToken) {
        this.restClient = restClientBuilder.build();
        this.leaveStatusUrl = leaveStatusUrl;
        this.internalToken = internalToken;
    }

    public void claimApprovedLeave(
            Long leaveId,
            String replayAttemptId,
            String authorizationHeader) {
        requireInternalToken();
        try {
            ApiResponse<BackendReplayCoordinationResponse> response = restClient.post()
                    .uri(coordinationUri(), leaveId)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .header("X-Internal-Service-Token", internalToken)
                    .body(Map.of("replayAttemptId", replayAttemptId))
                    .retrieve()
                    .body(responseType());
            if (response == null
                    || !response.success()
                    || response.data() == null
                    || !leaveId.equals(response.data().leaveId())
                    || !replayAttemptId.equals(response.data().replayAttemptId())
                    || !"ACTIVE".equals(response.data().state())) {
                throw new LeaveStatusVerificationException();
            }
        } catch (RestClientException exception) {
            throw new LeaveStatusVerificationException();
        }
    }

    public Optional<String> findActiveClaim(Long leaveId, String authorizationHeader) {
        requireInternalToken();
        try {
            ApiResponse<BackendReplayCoordinationResponse> response = restClient.get()
                    .uri(coordinationUri(), leaveId)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .header("X-Internal-Service-Token", internalToken)
                    .retrieve()
                    .body(responseType());
            if (response == null || !response.success()) {
                throw new LeaveStatusVerificationException();
            }
            if (response.data() == null) {
                return Optional.empty();
            }
            if (!leaveId.equals(response.data().leaveId())
                    || response.data().replayAttemptId() == null
                    || !"ACTIVE".equals(response.data().state())) {
                throw new LeaveStatusVerificationException();
            }
            return Optional.of(response.data().replayAttemptId());
        } catch (RestClientException exception) {
            throw new LeaveStatusVerificationException();
        }
    }

    public void releaseClaim(
            Long leaveId,
            String replayAttemptId,
            String authorizationHeader) {
        requireInternalToken();
        try {
            ApiResponse<BackendReplayCoordinationResponse> response = restClient.delete()
                    .uri(coordinationUri() + "/{replayAttemptId}", leaveId, replayAttemptId)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .header("X-Internal-Service-Token", internalToken)
                    .retrieve()
                    .body(responseType());
            if (response == null
                    || !response.success()
                    || response.data() == null
                    || !leaveId.equals(response.data().leaveId())
                    || !replayAttemptId.equals(response.data().replayAttemptId())) {
                throw new LeaveStatusVerificationException();
            }
        } catch (RestClientException exception) {
            throw new LeaveStatusVerificationException();
        }
    }

    private void requireInternalToken() {
        if (internalToken == null || internalToken.isBlank()) {
            throw new LeaveStatusVerificationException();
        }
    }

    private String coordinationUri() {
        return leaveStatusUrl + "/{leaveId}/replay-coordination";
    }

    private ParameterizedTypeReference<ApiResponse<BackendReplayCoordinationResponse>> responseType() {
        return new ParameterizedTypeReference<>() {
        };
    }
}
