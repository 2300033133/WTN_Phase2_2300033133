package com.payroll.userservice.controller;

import com.payroll.userservice.dto.CreateUserAccountRequest;
import com.payroll.userservice.dto.UserAccountResponse;
import com.payroll.userservice.service.UserAccountService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/users")
public class UserAccountController {

    private final UserAccountService userService;

    public UserAccountController(UserAccountService userService) {
        this.userService = userService;
    }

    @GetMapping("/username/{username}")
    public UserAccountResponse findByUsername(@PathVariable String username) {
        return userService.findByUsername(username);
    }

    @GetMapping("/{userId}")
    public UserAccountResponse findById(@PathVariable Long userId) {
        return userService.findById(userId);
    }

    @GetMapping("/employee/{employeeId}")
    public UserAccountResponse findByEmployeeId(@PathVariable Long employeeId) {
        return userService.findByEmployeeId(employeeId);
    }

    @PostMapping
    public UserAccountResponse create(@Valid @RequestBody CreateUserAccountRequest request) {
        return userService.create(request);
    }
}
