package com.payroll.department.security;

import com.payroll.department.config.SecurityConfig;
import com.payroll.department.controller.DepartmentController;
import com.payroll.department.dto.DepartmentResponse;
import com.payroll.department.service.DepartmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DepartmentController.class)
@Import({
        SecurityConfig.class,
        DepartmentJwtAuthenticationFilter.class,
        DepartmentControllerSecurityTest.TestBeans.class
})
class DepartmentControllerSecurityTest {

    @TestConfiguration
    static class TestBeans {
        @Bean
        RestTemplateBuilder restTemplateBuilder() {
            return new RestTemplateBuilder();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BackendAuthContextClient authContextClient;

    @MockBean
    private DepartmentService departmentService;

    @Test
    void rejectsUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/departments"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(departmentService);
    }

    @Test
    void rejectsInvalidTokenAndDisabledAccount() throws Exception {
        when(authContextClient.resolve("invalid-token"))
                .thenThrow(new BadCredentialsException("rejected"));
        when(authContextClient.resolve("disabled-token"))
                .thenReturn(new AuthContextResponse(3L, "disabled", "ADMIN", false, null));

        mockMvc.perform(get("/api/departments")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/departments")
                        .header("Authorization", "Bearer disabled-token"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(departmentService);
    }

    @Test
    void preservesDepartmentRoleRules() throws Exception {
        when(authContextClient.resolve("employee-token"))
                .thenReturn(new AuthContextResponse(3L, "worker", "EMPLOYEE", true, 17L));
        when(authContextClient.resolve("hr-token"))
                .thenReturn(new AuthContextResponse(4L, "hr", "HR", true, null));
        when(departmentService.getAllDepartments())
                .thenReturn(List.of(new DepartmentResponse(7L, "Engineering", null, 2)));
        when(departmentService.addDepartment(any())).thenReturn(
                new DepartmentResponse(8L, "People", null, 0));

        mockMvc.perform(get("/api/departments")
                        .header("Authorization", "Bearer employee-token"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/departments/7")
                        .header("Authorization", "Bearer employee-token"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/departments/7")
                        .header("Authorization", "Bearer hr-token"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer hr-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"People\",\"description\":\"People operations\"}"))
                .andExpect(status().isCreated());

        verify(departmentService).getAllDepartments();
        verify(departmentService, never()).getDepartmentById(7L);
        verify(departmentService, never()).deleteDepartment(7L);
    }

    @Test
    void authenticationProviderFailureReturnsUnavailableInsteadOfAllowingRequest() throws Exception {
        when(authContextClient.resolve("worker-token"))
                .thenThrow(new AuthContextUnavailableException("not available"));

        mockMvc.perform(get("/api/departments")
                        .header("Authorization", "Bearer worker-token"))
                .andExpect(status().isServiceUnavailable());
        verifyNoInteractions(departmentService);
    }
}
