package com.payroll.userservice.service;

import com.payroll.userservice.dto.CreateUserAccountRequest;
import com.payroll.userservice.dto.UserAccountResponse;
import com.payroll.userservice.entity.UserAccount;
import com.payroll.userservice.mapper.UserAccountMapper;
import com.payroll.userservice.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class UserAccountService {

    private final UserAccountRepository userRepository;
    private final UserAccountMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final boolean accountWritesEnabled;

    public UserAccountService(
            UserAccountRepository userRepository,
            UserAccountMapper mapper,
            PasswordEncoder passwordEncoder,
            @Value("${user-service.account-writes-enabled:false}") boolean accountWritesEnabled) {
        this.userRepository = userRepository;
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
        this.accountWritesEnabled = accountWritesEnabled;
    }

    @Transactional(readOnly = true)
    public UserAccountResponse findByUsername(String username) {
        return userRepository.findByUsername(username)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
    }

    @Transactional(readOnly = true)
    public UserAccountResponse findById(Long userId) {
        return userRepository.findById(userId)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
    }

    @Transactional(readOnly = true)
    public UserAccountResponse findByEmployeeId(Long employeeId) {
        return userRepository.findByEmployeeId(employeeId)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
    }

    @Transactional
    public UserAccountResponse create(CreateUserAccountRequest request) {
        if (!accountWritesEnabled) {
            throw new AccessDeniedException("UserService account writes are disabled");
        }
        if (userRepository.existsByUsername(request.username()) || userRepository.existsByEmail(request.email())) {
            throw new ResponseStatusException(CONFLICT, "Username or email is already in use");
        }
        if (request.employeeId() != null && userRepository.existsByEmployeeId(request.employeeId())) {
            throw new ResponseStatusException(CONFLICT, "Employee already has a linked user account");
        }

        UserAccount user = new UserAccount();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setEnabled(true);
        user.setEmployeeId(request.employeeId());
        return mapper.toResponse(userRepository.save(user));
    }
}
