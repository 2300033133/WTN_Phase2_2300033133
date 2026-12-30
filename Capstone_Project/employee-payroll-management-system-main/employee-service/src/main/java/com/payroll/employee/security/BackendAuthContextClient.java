package com.payroll.employee.security;

import com.payroll.employee.dto.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

@Component
public class BackendAuthContextClient {

    private static final ParameterizedTypeReference<ApiResponse<AuthContextResponse>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {
            };
    private static final String INTERNAL_SERVICE_TOKEN_HEADER = "X-Internal-Service-Token";

    private final RestTemplate restTemplate;
    private final String contextUri;
    private final String internalServiceToken;

    public BackendAuthContextClient(
            RestTemplate restTemplate,
            @Value("${employee.auth.context-uri}") String contextUri,
            @Value("${employee.auth.internal-token:}") String internalServiceToken) {
        this.restTemplate = restTemplate;
        this.contextUri = contextUri;
        this.internalServiceToken = internalServiceToken;
    }

    public AuthContextResponse resolve(String accessToken) {
        if (internalServiceToken.isBlank()) {
            throw new AuthContextUnavailableException("EmployeeService internal token is not configured");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.set(INTERNAL_SERVICE_TOKEN_HEADER, internalServiceToken);

        try {
            ResponseEntity<ApiResponse<AuthContextResponse>> response = restTemplate.exchange(
                    contextUri,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    RESPONSE_TYPE);
            ApiResponse<AuthContextResponse> body = response.getBody();
            if (body == null || !body.success() || body.data() == null) {
                throw new AuthContextUnavailableException("Authentication context response was incomplete");
            }
            return body.data();
        } catch (HttpClientErrorException.Unauthorized exception) {
            throw new BadCredentialsException("Access token was rejected");
        } catch (HttpStatusCodeException | ResourceAccessException exception) {
            throw new AuthContextUnavailableException("Authentication provider is unavailable", exception);
        }
    }
}
