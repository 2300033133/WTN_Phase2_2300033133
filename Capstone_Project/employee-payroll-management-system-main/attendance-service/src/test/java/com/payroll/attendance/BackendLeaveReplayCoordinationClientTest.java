package com.payroll.attendance;

import com.payroll.attendance.exception.LeaveStatusVerificationException;
import com.payroll.attendance.security.BackendLeaveReplayCoordinationClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BackendLeaveReplayCoordinationClientTest {

    private static final String BASE_URL = "http://backend/internal/attendance/leaves";
    private static final String ATTEMPT_ID = "7f28a194-0a7e-41a2-8fd5-6d3ce6cdce3e";

    @Test
    void atomicallyClaimsOnlyAnApprovedLeaveWithBothAuthenticationHeaders() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        BackendLeaveReplayCoordinationClient client =
                new BackendLeaveReplayCoordinationClient(builder, BASE_URL, "internal-test-token");
        server.expect(requestTo(BASE_URL + "/42/replay-coordination"))
                .andExpect(method(POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer operator-token"))
                .andExpect(header("X-Internal-Service-Token", "internal-test-token"))
                .andExpect(content().json("{\"replayAttemptId\":\"" + ATTEMPT_ID + "\"}"))
                .andRespond(withSuccess(
                        "{\"success\":true,\"data\":{\"leaveId\":42,\"replayAttemptId\":\""
                                + ATTEMPT_ID + "\",\"state\":\"ACTIVE\"},\"timestamp\":1}",
                        MediaType.APPLICATION_JSON));

        client.claimApprovedLeave(42L, ATTEMPT_ID, "Bearer operator-token");
        server.verify();
    }

    @Test
    void failsClosedWhenBackendRejectsOrCannotBeReached() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        BackendLeaveReplayCoordinationClient client =
                new BackendLeaveReplayCoordinationClient(builder, BASE_URL, "internal-test-token");
        server.expect(requestTo(BASE_URL + "/42/replay-coordination"))
                .andRespond(withStatus(HttpStatus.CONFLICT));

        assertThatThrownBy(() ->
                client.claimApprovedLeave(42L, ATTEMPT_ID, "Bearer operator-token"))
                .isInstanceOf(LeaveStatusVerificationException.class);
        server.verify();
    }

    @Test
    void readsAndReleasesAClaimIdempotently() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        BackendLeaveReplayCoordinationClient client =
                new BackendLeaveReplayCoordinationClient(builder, BASE_URL, "internal-test-token");
        server.expect(requestTo(BASE_URL + "/42/replay-coordination"))
                .andExpect(method(GET))
                .andRespond(withSuccess(
                        "{\"success\":true,\"data\":{\"leaveId\":42,\"replayAttemptId\":\""
                                + ATTEMPT_ID + "\",\"state\":\"ACTIVE\"},\"timestamp\":1}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE_URL + "/42/replay-coordination/" + ATTEMPT_ID))
                .andExpect(method(DELETE))
                .andRespond(withSuccess(
                        "{\"success\":true,\"data\":{\"leaveId\":42,\"replayAttemptId\":\""
                                + ATTEMPT_ID + "\",\"state\":\"RELEASED\"},\"timestamp\":1}",
                        MediaType.APPLICATION_JSON));

        assertThat(client.findActiveClaim(42L, "Bearer operator-token"))
                .isEqualTo(Optional.of(ATTEMPT_ID));
        client.releaseClaim(42L, ATTEMPT_ID, "Bearer operator-token");
        server.verify();
    }

    @Test
    void backendOutageDuringRecoveryIsFailClosed() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        BackendLeaveReplayCoordinationClient client =
                new BackendLeaveReplayCoordinationClient(builder, BASE_URL, "internal-test-token");
        server.expect(requestTo(BASE_URL + "/42/replay-coordination"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.findActiveClaim(42L, "Bearer operator-token"))
                .isInstanceOf(LeaveStatusVerificationException.class);
        server.verify();
    }
}
