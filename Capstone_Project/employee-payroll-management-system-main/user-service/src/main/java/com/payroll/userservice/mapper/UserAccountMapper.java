package com.payroll.userservice.mapper;

import com.payroll.userservice.dto.UserAccountResponse;
import com.payroll.userservice.entity.UserAccount;
import org.springframework.stereotype.Component;

@Component
public class UserAccountMapper {

    public UserAccountResponse toResponse(UserAccount user) {
        return new UserAccountResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole(),
                user.isEnabled(),
                user.getEmployeeId(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }
}
