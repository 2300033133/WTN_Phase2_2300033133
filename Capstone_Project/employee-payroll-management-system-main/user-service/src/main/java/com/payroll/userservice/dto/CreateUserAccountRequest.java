package com.payroll.userservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserAccountRequest(
        @NotBlank @Size(max = 50) String username,
        @NotBlank @Email @Size(max = 100) String email,
        @NotBlank @Size(min = 8, max = 100) String password,
        @NotBlank @Pattern(regexp = "ADMIN|HR|EMPLOYEE") String role,
        Long employeeId) {

    @Override
    public String toString() {
        return "CreateUserAccountRequest[username=" + username
                + ", email=" + email
                + ", role=" + role
                + ", employeeId=" + employeeId
                + ", password=[REDACTED]]";
    }
}
