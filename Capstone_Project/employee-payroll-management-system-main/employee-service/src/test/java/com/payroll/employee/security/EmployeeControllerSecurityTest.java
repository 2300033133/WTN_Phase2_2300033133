package com.payroll.employee.security;

import com.payroll.employee.config.SecurityConfig;
import com.payroll.employee.controller.EmployeeController;
import com.payroll.employee.dto.EmployeeResponse;
import com.payroll.employee.service.EmployeeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EmployeeController.class)
@Import({
        SecurityConfig.class,
        EmployeeJwtAuthenticationFilter.class,
        EmployeeAccessService.class,
        EmployeeControllerSecurityTest.TestBeans.class
})
@TestPropertySource(properties = "employee.auth.context-uri=http://employee-payroll-system/internal/auth/context")
class EmployeeControllerSecurityTest {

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
    private EmployeeService employeeService;

    @Test
    void unauthenticatedRequestIsRejectedWithoutCallingBusinessService() throws Exception {
        mockMvc.perform(get("/api/employees"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(employeeService);
    }

    @Test
    void invalidJwtIsRejectedByBackendAuthContext() throws Exception {
        when(authContextClient.resolve("invalid-token")).thenThrow(new BadCredentialsException("rejected"));

        mockMvc.perform(get("/api/employees").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(employeeService);
    }

    @Test
    void employeeCanGetOwnRecordButNotAnotherEmployeesRecord() throws Exception {
        when(authContextClient.resolve("employee-token"))
                .thenReturn(new AuthContextResponse(3L, "worker", "EMPLOYEE", true, 17L));
        when(employeeService.getEmployeeById(17L)).thenReturn(response());

        mockMvc.perform(get("/api/employees/17").header("Authorization", "Bearer employee-token"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/employees/18").header("Authorization", "Bearer employee-token"))
                .andExpect(status().isForbidden());
        verify(employeeService).getEmployeeById(17L);
        verify(employeeService, never()).getEmployeeById(18L);
    }

    @Test
    void employeeCannotCreateAndHrCanCreate() throws Exception {
        String request = """
                {"employeeCode":"EMP-1","firstName":"Alex","lastName":"Employee",
                "email":"alex@example.com","departmentId":7,"basicSalary":5100}
                """;
        when(authContextClient.resolve("employee-token"))
                .thenReturn(new AuthContextResponse(3L, "worker", "EMPLOYEE", true, 17L));

        mockMvc.perform(post("/api/employees")
                        .header("Authorization", "Bearer employee-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());
        verify(employeeService, never()).addEmployee(any());

        when(authContextClient.resolve("hr-token"))
                .thenReturn(new AuthContextResponse(4L, "hr", "HR", true, null));
        when(employeeService.addEmployee(any())).thenReturn(response());
        mockMvc.perform(post("/api/employees")
                        .header("Authorization", "Bearer hr-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());
    }

    @Test
    void invalidEmployeeRequestIsRejectedBeforeBusinessService() throws Exception {
        when(authContextClient.resolve("hr-token"))
                .thenReturn(new AuthContextResponse(4L, "hr", "HR", true, null));

        mockMvc.perform(post("/api/employees")
                        .header("Authorization", "Bearer hr-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"employeeCode":"EMP-1","firstName":"Alex","lastName":"Employee",
                                "email":"not-an-email","departmentId":7,"basicSalary":5100}
                                """))
                .andExpect(status().isBadRequest());
        verify(employeeService, never()).addEmployee(any());
    }

    @Test
    void adminCanUpdateAndHrCanSoftDeleteEmployee() throws Exception {
        String request = """
                {"employeeCode":"EMP-1","firstName":"Alex","lastName":"Employee",
                "email":"alex@example.com","departmentId":7,"basicSalary":5100}
                """;
        when(authContextClient.resolve("admin-token"))
                .thenReturn(new AuthContextResponse(1L, "admin", "ADMIN", true, null));
        when(employeeService.updateEmployee(any(), any())).thenReturn(response());

        mockMvc.perform(put("/api/employees/17")
                        .header("Authorization", "Bearer admin-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk());

        when(authContextClient.resolve("hr-token"))
                .thenReturn(new AuthContextResponse(4L, "hr", "HR", true, null));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/employees/17")
                        .header("Authorization", "Bearer hr-token"))
                .andExpect(status().isOk());
        verify(employeeService).updateEmployee(any(), any());
        verify(employeeService).deleteEmployee(17L);
    }

    @Test
    void authenticationProviderFailureReturns503() throws Exception {
        when(authContextClient.resolve("worker-token"))
                .thenThrow(new AuthContextUnavailableException("not available"));

        mockMvc.perform(get("/api/employees").header("Authorization", "Bearer worker-token"))
                .andExpect(status().isServiceUnavailable());
        verifyNoInteractions(employeeService);
    }

    private EmployeeResponse response() {
        return new EmployeeResponse(
                17L, "EMP-1", "Alex", "Employee", "alex@example.com", null, "Engineer",
                7L, "Engineering", null, new BigDecimal("5100.00"), BigDecimal.ZERO,
                BigDecimal.ZERO, "ACTIVE", null);
    }
}
