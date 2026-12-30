package com.payroll.attendance.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class AttendanceJwtAuthenticationFilterTest {

    private InspectableAttendanceJwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new InspectableAttendanceJwtAuthenticationFilter(
                mock(BackendAuthContextClient.class),
                new ObjectMapper());
    }

    @Test
    void skipsOpenApiDocumentationPaths() {
        assertTrue(filter.shouldSkip(request("/v3/api-docs")));
        assertTrue(filter.shouldSkip(request("/v3/api-docs/openapi.json")));
    }

    @Test
    void doesNotSkipProtectedAttendanceApiPaths() {
        assertFalse(filter.shouldSkip(request("/api/attendance")));
        assertFalse(filter.shouldSkip(request("/api/attendance/123")));
    }

    @Test
    void preservesExistingDocumentationAndHealthExclusions() {
        assertTrue(filter.shouldSkip(request("/api-docs")));
        assertTrue(filter.shouldSkip(request("/api-docs/config")));
        assertTrue(filter.shouldSkip(request("/swagger-ui.html")));
        assertTrue(filter.shouldSkip(request("/swagger-ui/index.html")));
        assertTrue(filter.shouldSkip(request("/actuator/health")));
        assertTrue(filter.shouldSkip(request("/actuator/health/readiness")));
    }

    private MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServletPath(path);
        return request;
    }

    private static class InspectableAttendanceJwtAuthenticationFilter extends AttendanceJwtAuthenticationFilter {

        private InspectableAttendanceJwtAuthenticationFilter(
                BackendAuthContextClient authContextClient,
                ObjectMapper objectMapper) {
            super(authContextClient, objectMapper);
        }

        private boolean shouldSkip(MockHttpServletRequest request) {
            return shouldNotFilter(request);
        }
    }
}
