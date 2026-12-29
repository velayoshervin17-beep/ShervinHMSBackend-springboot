package com.shervin_hms_project.hms.service;

import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.auth.RegisterRequest;
import com.shervin_hms_project.hms.entity.Role;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.notification.event.UserRegisteredEvent;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.EmployeeRoleRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.JwtService;
import com.shervin_hms_project.hms.security.event.SecurityEventService;
import com.shervin_hms_project.hms.security.ratelimit.LoginAttemptLimiter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceNotificationTest {

    @Test
    void register_publishesUserRegisteredEventAfterSuccessfulSave() {
        UserRepository userRepository = mock(UserRepository.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
        EmployeeRoleRepository employeeRoleRepository = mock(EmployeeRoleRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
        JwtService jwtService = mock(JwtService.class);
        AuditService auditService = mock(AuditService.class);
        SecurityEventService securityEventService = mock(SecurityEventService.class);
        RbacResponseMapper rbacResponseMapper = mock(RbacResponseMapper.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);

        AuthService authService = new AuthService(
                userRepository, roleRepository, employeeRepository, employeeRoleRepository, passwordEncoder,
                authenticationManager, jwtService, auditService, securityEventService,
                rbacResponseMapper, eventPublisher, mock(LoginAttemptLimiter.class)
        );

        Role role = Role.builder().id(2L).name("NURSE").build();
        User saved = User.builder().id(42L).email("nurse@hms.local").passwordHash("hashed").role(role).isActive(true).build();

        when(userRepository.existsByEmail("nurse@hms.local")).thenReturn(false);
        when(roleRepository.findById(2L)).thenReturn(Optional.of(role));
        when(passwordEncoder.encode("Password123!")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.findDetailedByEmail("nurse@hms.local")).thenReturn(Optional.of(saved));
        when(rbacResponseMapper.toRoleDto(role)).thenReturn(null);

        RegisterRequest request = new RegisterRequest();
        request.setEmail("nurse@hms.local");
        request.setPassword("Password123!");
        request.setRoleId(2L);

        authService.register(request);

        ArgumentCaptor<UserRegisteredEvent> captor = ArgumentCaptor.forClass(UserRegisteredEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        UserRegisteredEvent event = captor.getValue();
        assertEquals(42L, event.userId());
        assertEquals("nurse@hms.local", event.email());
        assertEquals("NURSE", event.roleName());
        assertEquals(null, event.triggeredByUserId());
        verify(userRepository).save(any(User.class));
        verify(userRepository).findDetailedByEmail(anyString());
    }
}
