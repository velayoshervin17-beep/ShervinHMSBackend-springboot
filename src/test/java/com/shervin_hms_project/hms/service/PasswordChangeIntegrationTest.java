package com.shervin_hms_project.hms.service;

import com.shervin_hms_project.hms.security.SessionCookie;
import jakarta.servlet.http.Cookie;
import com.jayway.jsonpath.JsonPath;
import com.shervin_hms_project.hms.audit.AuditLogRepository;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest(properties = "app.rate-limit.login-attempts=5")
@AutoConfigureMockMvc
@Transactional
class PasswordChangeIntegrationTest {

    private static final String OWN = "My-own-password-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private EntityManager entityManager;

    @Value("${app.accounts.default-password}")
    private String defaultPassword;

    private User nurse;
    /** The token from the last session cookie. */
    private String session;

    /** Not marked, like an account from before the column existed. */
    @BeforeEach
    void createNurse() {
        nurse = userRepository.saveAndFlush(User.builder().email(UUID.randomUUID() + "@test.local")
                .passwordHash(passwordEncoder.encode(defaultPassword)).role(roleRepository.findByName("NURSE").orElseThrow()).build());
    }

    @Test
    void theDefaultPasswordOpensNothingUntilItIsChanged() throws Exception {
        String first = login(defaultPassword);
        assertTrue((boolean) JsonPath.read(call(first, HttpMethod.GET, "/api/me", null, 200), "$.mustChangePassword"));
        call(first, HttpMethod.GET, "/api/patients", null, 403);
        call(first, HttpMethod.GET, "/api/notifications", null, 403);
        call(first, HttpMethod.GET, "/api/me/", null, 403);

        change(first, "wrong-password", OWN, 400);
        change(first, defaultPassword, "short", 400);
        change(first, defaultPassword, "a".repeat(73), 400);
        change(first, defaultPassword, defaultPassword, 400);
        change(first, defaultPassword, OWN, 204);
        String next = session;

        call(next, HttpMethod.GET, "/api/patients", null, 200);
        assertFalse((boolean) JsonPath.read(call(next, HttpMethod.GET, "/api/me", null, 200), "$.mustChangePassword"));
        call(first, HttpMethod.GET, "/api/me", null, 401);
        call(null, HttpMethod.POST, "/api/auth/login", credentials(defaultPassword), 401);
        call(login(OWN), HttpMethod.GET, "/api/patients", null, 200);

        var rows = auditLogRepository.findAll().stream().filter(row -> "CHANGE_PASSWORD".equals(row.getAction())
                && nurse.getId().equals(row.getEntityId())).toList();
        assertEquals(1, rows.size());
    }

    @Test
    void guessingTheCurrentPasswordIsLimited() throws Exception {
        String token = login(defaultPassword);
        for (int i = 0; i < 5; i++) {
            change(token, "wrong-password", OWN, 400);
        }
        change(token, defaultPassword, OWN, 429);
    }

    @Test
    void changingAPasswordNeedsASignIn() throws Exception {
        change(null, defaultPassword, OWN, 401);
    }

    private String login(String password) throws Exception {
        call(null, HttpMethod.POST, "/api/auth/login", credentials(password), 204);
        entityManager.refresh(nurse);
        return session;
    }

    private String credentials(String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(nurse.getEmail(), password);
    }

    private String change(String token, String current, String next, int expected) throws Exception {
        return call(token, HttpMethod.POST, "/api/me/password",
                "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next), expected);
    }

    private String call(String token, HttpMethod method, String url, String body, int expected) throws Exception {
        var call = request(method, url).with(csrf());
        if (token != null) {
            call.cookie(new Cookie(SessionCookie.NAME, token));
        }
        if (body != null) {
            call.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mockMvc.perform(call).andReturn().getResponse();
        assertEquals(expected, response.getStatus(), method + " " + url + ": " + response.getContentAsString());
        if (response.getCookie(SessionCookie.NAME) != null) {
            session = response.getCookie(SessionCookie.NAME).getValue();
        }
        return response.getContentAsString();
    }
}
