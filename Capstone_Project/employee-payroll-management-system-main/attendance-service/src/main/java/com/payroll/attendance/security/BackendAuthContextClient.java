package com.payroll.attendance.security;

import com.payroll.attendance.dto.ApiResponse;
import com.payroll.attendance.exception.AuthContextUnavailableException;
import com.payroll.attendance.exception.InternalServiceAuthenticationException;
import com.payroll.attendance.exception.InvalidBearerTokenException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class BackendAuthContextClient {

    private final RestClient restClient;
    private final String authContextUrl;
    private final String internalToken;

    public BackendAuthContextClient(
            RestClient.Builder restClientBuilder,
            @Value("${app.attendance.auth-context-url}") String authContextUrl,
            @Value("${app.attendance.internal-token:}") String internalToken) {
        this.restClient = restClientBuilder.build();
        this.authContextUrl = authContextUrl;
        this.internalToken = internalToken;
    }

    public EmployeeAuthContextResponse validate(String authorizationHeader) {
        if (internalToken == null || internalToken.isBlank()) {
            throw new InternalServiceAuthenticationException();
        }
        try {
            ApiResponse<EmployeeAuthContextResponse> response = restClient.get()
                    .uri(authContextUrl)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .header("X-Internal-Service-Token", internalToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (response == null || !response.success() || response.data() == null) {
                throw new AuthContextUnavailableException();
            }
            return response.data();
        } catch (HttpClientErrorException.Unauthorized exception) {
            throw new InvalidBearerTokenException();
        } catch (HttpClientErrorException.Forbidden exception) {
            throw new InternalServiceAuthenticationException();
        } catch (RestClientException exception) {
            throw new AuthContextUnavailableException();
        }
    }
}
