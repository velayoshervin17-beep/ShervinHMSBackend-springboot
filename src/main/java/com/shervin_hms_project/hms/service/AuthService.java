package com.shervin_hms_project.hms.service;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.audit.AuditStatus;
import com.shervin_hms_project.hms.dto.auth.LoginRequest;
import com.shervin_hms_project.hms.dto.auth.RegisterRequest;
import com.shervin_hms_project.hms.dto.auth.UserAccountResponse;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.EmployeeRole;
import com.shervin_hms_project.hms.entity.Role;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.notification.event.UserRegisteredEvent;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.EmployeeRoleRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.JwtService;
import com.shervin_hms_project.hms.security.UserPrincipal;
import com.shervin_hms_project.hms.security.event.SecurityEventService;
import com.shervin_hms_project.hms.security.ratelimit.LoginAttemptLimiter;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeRoleRepository employeeRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final SecurityEventService securityEventService;
    private final RbacResponseMapper rbacResponseMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final LoginAttemptLimiter loginAttemptLimiter;

    @Value("${app.accounts.default-password}")
    private String defaultPassword;

    @Transactional
    public UserAccountResponse register(RegisterRequest request) {
        try {
            String email = normalizeEmail(request.getEmail());
            if (userRepository.existsByEmail(email)) {
                throw new ResponseStatusException(CONFLICT, "Email is already registered");
            }
            if (request.getRoleId() == null) {
                throw new ResponseStatusException(BAD_REQUEST, "roleId is required");
            }

            Role role = roleRepository.findById(request.getRoleId())
                    .orElseThrow(() -> new ResponseStatusException(BAD_REQUEST, "Role not found"));

            Employee employee = null;
            if (request.getEmployeeId() != null) {
                employee = employeeRepository.findById(request.getEmployeeId())
                        .orElseThrow(() -> new ResponseStatusException(BAD_REQUEST, "Employee not found"));

                EmployeeRole employeeRole = employeeRoleRepository.findByEmployeeId(employee.getId())
                        .orElseThrow(() -> new ResponseStatusException(BAD_REQUEST,
                                "Employee has no role assignment; assign a role before creating a user"));
                Role assignedRole = employeeRole.getRole();
                if (assignedRole == null || !Objects.equals(assignedRole.getId(), role.getId())) {
                    throw new ResponseStatusException(BAD_REQUEST,
                            "Requested roleId must match the employee's assigned role");
                }
            }

            User user = User.builder()
                    .email(email)
                    .passwordHash(passwordEncoder.encode(request.getPassword()))
                    .role(role)
                    .employee(employee)
                    .isActive(true)
                    .build();

            userRepository.save(user);
            User saved = userRepository.findDetailedByEmail(email)
                    .orElseThrow(() -> new ResponseStatusException(BAD_REQUEST, "Unable to load registered user"));

            Map<String, Object> newValues = registrationValues(request, role, saved);
            auditService.log(AuditLogRequest.builder()
                    .module("USER_ACCOUNTS")
                    .action("REGISTER")
                    .entityType("USER")
                    .entityId(saved.getId())
                    .description("Registered user account for " + saved.getEmail())
                    .newValues(newValues)
                    .status(AuditStatus.SUCCESS)
                    .build());

            eventPublisher.publishEvent(new UserRegisteredEvent(
                    saved.getId(),
                    saved.getEmail(),
                    role.getName(),
                    currentActorUserId()
            ));

            return new UserAccountResponse(
                    saved.getId(),
                    saved.getEmail(),
                    request.getEmployeeId(),
                    Boolean.TRUE.equals(saved.getIsActive()),
                    rbacResponseMapper.toRoleDto(role));
        } catch (RuntimeException ex) {
            auditRegistrationFailure(request, ex);
            throw ex;
        }
    }

    /** Returns the token of the new session. */
    @Transactional
    public String login(LoginRequest request) {
        String email = normalizeEmail(request.getEmail());
        try {
            loginAttemptLimiter.beforeAttempt(email);
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.getPassword())
            );

            UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
            loginAttemptLimiter.onSuccess(email);
            userRepository.recordLogin(principal.getId(), LocalDateTime.now());
            if (defaultPassword.equals(request.getPassword())) {
                userRepository.requirePasswordChange(principal.getId());
            }
            recordLoginSuccess(email, principal.getId());
            return jwtService.generateToken(principal);
        } catch (RuntimeException ex) {
            recordLoginFailure(email, ex);
            throw ex;
        }
    }

    private Map<String, Object> registrationValues(RegisterRequest request, Role role, User saved) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("email", saved.getEmail());
        values.put("userId", saved.getId());
        values.put("roleId", role == null ? null : role.getId());
        values.put("roleName", role == null ? null : role.getName());
        values.put("employeeId", request.getEmployeeId());
        values.put("isActive", saved.getIsActive());
        return values;
    }

    private void auditRegistrationFailure(RegisterRequest request, RuntimeException ex) {
        Map<String, Object> attempted = new LinkedHashMap<>();
        if (request != null) {
            attempted.put("email", normalizeEmail(request.getEmail()));
            attempted.put("roleId", request.getRoleId());
            attempted.put("employeeId", request.getEmployeeId());
        }

        try {
            auditService.log(AuditLogRequest.builder()
                    .module("USER_ACCOUNTS")
                    .action("REGISTER")
                    .entityType("USER")
                    .description("Registration failed: " + safeReason(ex))
                    .newValues(attempted)
                    .status(AuditStatus.FAILED)
                    .build());
        } catch (Exception auditEx) {
            log.warn("Could not write failed registration audit", auditEx);
        }
    }

    private void recordLoginSuccess(String email, Long userId) {
        try {
            securityEventService.loginSuccess(email, userId);
        } catch (Exception eventEx) {
            log.warn("Could not write login success security event", eventEx);
        }
    }

    private void recordLoginFailure(String email, RuntimeException ex) {
        try {
            securityEventService.loginFailure(email, ex.getClass().getSimpleName());
        } catch (Exception eventEx) {
            log.warn("Could not write login failure security event", eventEx);
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }

    private Long currentActorUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return null;
    }

    private String safeReason(RuntimeException ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            return ex.getClass().getSimpleName();
        }
        return message.length() <= 1000 ? message : message.substring(0, 1000);
    }
}
