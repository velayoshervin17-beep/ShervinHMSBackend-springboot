package com.shervin_hms_project.hms.controller;

import com.shervin_hms_project.hms.dto.auth.LoginRequest;
import com.shervin_hms_project.hms.dto.auth.RegisterRequest;
import com.shervin_hms_project.hms.dto.auth.UserAccountResponse;
import com.shervin_hms_project.hms.security.SessionCookie;
import com.shervin_hms_project.hms.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SessionCookie sessionCookie;

    /** Only a super admin creates user accounts. The User Accounts permission is not enough. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@rbac.isSuperAdmin()")
    public UserAccountResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    /** The token goes into a cookie, never into the response body. */
    @PostMapping("/login")
    public ResponseEntity<Void> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, sessionCookie.create(authService.login(request)).toString()).build();
    }

    /** Open to everyone, so that an expired session can be cleared too. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, sessionCookie.clear().toString()).build();
    }
}
