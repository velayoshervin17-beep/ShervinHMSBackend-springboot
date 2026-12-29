package com.shervin_hms_project.hms.service;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.auth.ChangePasswordRequest;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.security.JwtService;
import com.shervin_hms_project.hms.security.UserPrincipal;
import com.shervin_hms_project.hms.security.ratelimit.LoginAttemptLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/** Lets the signed-in person replace their own password. */
@Service
@RequiredArgsConstructor
public class PasswordService {

    private static final int MIN_LENGTH = 8;
    /** BCrypt cannot use more than this. */
    private static final int MAX_BYTES = 72;

    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final JwtService jwtService;
    private final AuditService auditService;

    @Value("${app.accounts.default-password}")
    private String defaultPassword;

    /** Returns the token to use from now on. Tokens from before the change no longer work. */
    @Transactional
    public String change(ChangePasswordRequest request) {
        User user = currentUserService.requireUser();
        loginAttemptLimiter.beforeAttempt(user.getEmail());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new HmsDomainException(BAD_REQUEST, "Current password is incorrect");
        }
        loginAttemptLimiter.onSuccess(user.getEmail());

        String newPassword = request.newPassword();
        if (newPassword.length() < MIN_LENGTH) {
            throw new HmsDomainException(BAD_REQUEST, "Use at least " + MIN_LENGTH + " characters");
        }
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new HmsDomainException(BAD_REQUEST, "The new password is too long");
        }
        if (newPassword.equals(defaultPassword) || newPassword.equals(request.currentPassword())) {
            throw new HmsDomainException(BAD_REQUEST, "Choose a password that is different from the current and default ones");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        userRepository.saveAndFlush(user);
        auditService.log(AuditLogRequest.builder()
                .module("USER_ACCOUNTS")
                .action("CHANGE_PASSWORD")
                .entityType("USER")
                .entityId(user.getId())
                .description("Changed own password")
                .build());
        return jwtService.generateToken(UserPrincipal.fromUser(user));
    }
}
