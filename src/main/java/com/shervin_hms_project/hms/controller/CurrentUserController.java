package com.shervin_hms_project.hms.controller;

import com.shervin_hms_project.hms.dto.auth.ChangePasswordRequest;
import com.shervin_hms_project.hms.dto.auth.CurrentUserResponse;
import com.shervin_hms_project.hms.security.SessionCookie;
import com.shervin_hms_project.hms.service.CurrentAccountService;
import com.shervin_hms_project.hms.service.PasswordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class CurrentUserController {

    private final CurrentAccountService currentAccountService;
    private final PasswordService passwordService;
    private final SessionCookie sessionCookie;

    /** Any signed-in user, own account only. */
    @GetMapping
    public CurrentUserResponse get() {
        return currentAccountService.get();
    }

    /** Any signed-in user, own account only. The old session ends, so the answer carries a new cookie. */
    @PostMapping("/password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, sessionCookie.create(passwordService.change(request)).toString()).build();
    }
}
