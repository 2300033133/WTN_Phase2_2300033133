package com.payroll.attendance;

import com.payroll.attendance.exception.AuthContextUnavailableException;
import com.payroll.attendance.exception.InternalServiceAuthenticationException;
import com.payroll.attendance.exception.InvalidBearerTokenException;
import com.payroll.attendance.security.BackendAuthContextClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

class BackendAuthContextClientTest {

    private static final String AUTH_CONTEXT_URL =
            "http://backend/internal/auth/attendance-context";

    @Test
    void backendForbiddenIsDiagnosedAsInternalServiceAuthenticationFailure() {
        String internalToken = UUID.randomUUID().toString();
        String bearerHeader = "Bearer " + UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(AUTH_CONTEXT_URL))
                .andExpect(method(GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, bearerHeader))
                .andExpect(header("X-Internal-Service-Token", internalToken))
                .andRespond(withStatus(FORBIDDEN));

        BackendAuthContextClient client =
                new BackendAuthContextClient(builder, AUTH_CONTEXT_URL, internalToken);
        InternalServiceAuthenticationException exception = assertThrows(
                InternalServiceAuthenticationException.class,
                () -> client.validate(bearerHeader));

        assertThat(exception.getMessage())
                .isEqualTo("AttendanceService internal authentication is not configured or was rejected");
        server.verify();
    }

    @Test
    void mapsUnauthorizedAndBackendFailureToDistinctFailClosedExceptions() {
        assertStatusMapsToException(UNAUTHORIZED, InvalidBearerTokenException.class);
        assertStatusMapsToException(INTERNAL_SERVER_ERROR, AuthContextUnavailableException.class);
    }

    @Test
    void refusesToCallBackendWithoutInternalTokenConfiguration() {
        BackendAuthContextClient client =
                new BackendAuthContextClient(RestClient.builder(), AUTH_CONTEXT_URL, "");

        assertThrows(InternalServiceAuthenticationException.class,
                () -> client.validate("Bearer " + UUID.randomUUID()));
    }

    private <T extends RuntimeException> void assertStatusMapsToException(
            org.springframework.http.HttpStatus status,
            Class<T> exceptionType) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(AUTH_CONTEXT_URL))
                .andRespond(withStatus(status));
        BackendAuthContextClient client =
                new BackendAuthContextClient(builder, AUTH_CONTEXT_URL, UUID.randomUUID().toString());

        assertThrows(exceptionType, () -> client.validate("Bearer " + UUID.randomUUID()));
        server.verify();
    }
}
