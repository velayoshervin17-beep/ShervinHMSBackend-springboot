package com.shervin_hms_project.hms.service;

import com.shervin_hms_project.hms.security.SessionCookie;
import jakarta.servlet.http.Cookie;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Not @Transactional: an open test session would hide lazy-loading errors in the login and token filter.
 * The property gives this class its own application, because csrf() in other tests replaces the real XSRF-TOKEN cookie.
 */
@SpringBootTest(properties = "spring.application.name=hms-sign-in-test")
@AutoConfigureMockMvc
class AuthLoginIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Value("${app.seed.super-admin.email}") private String email;
    @Value("${app.seed.super-admin.password}") private String password;

    @Test
    void theTokenIsOnlyInACookieThatJavaScriptCannotRead() throws Exception {
        var response = signIn();
        assertEquals("", response.getContentAsString());
        String header = response.getHeaders(HttpHeaders.SET_COOKIE).stream().filter(c -> c.startsWith(SessionCookie.NAME)).findFirst().orElseThrow();
        for (String part : List.of("HttpOnly", "Secure", "SameSite=Strict", "Path=/api")) {
            assertTrue(header.contains(part), part);
        }

        Cookie session = response.getCookie(SessionCookie.NAME);
        mockMvc.perform(get("/api/patients").cookie(session)).andExpect(status().isOk());
        mockMvc.perform(get("/api/patients")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/patients").header(HttpHeaders.AUTHORIZATION, "Bearer " + session.getValue()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aChangeNeedsTheHeaderThatOnlyThisSiteCanSend() throws Exception {
        Cookie session = signIn().getCookie(SessionCookie.NAME);
        String url = "/api/notifications/read-all";
        Cookie csrf = mockMvc.perform(get("/api/me").cookie(session)).andExpect(status().isOk())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertFalse(csrf.isHttpOnly());

        mockMvc.perform(patch(url).cookie(session)).andExpect(status().isForbidden());
        mockMvc.perform(patch(url).cookie(session, csrf)).andExpect(status().isForbidden());
        mockMvc.perform(patch(url).cookie(session, csrf).header("X-XSRF-TOKEN", "guess")).andExpect(status().isForbidden());
        mockMvc.perform(patch(url).cookie(session, csrf).header("X-XSRF-TOKEN", csrf.getValue())).andExpect(status().is2xxSuccessful());
    }

    @Test
    void signingOutClearsTheCookie() throws Exception {
        Cookie csrf = mockMvc.perform(get("/api/me")).andExpect(status().isUnauthorized()).andReturn().getResponse().getCookie("XSRF-TOKEN");
        Cookie cleared = mockMvc.perform(post("/api/auth/logout").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue()))
                .andExpect(status().isNoContent()).andReturn().getResponse().getCookie(SessionCookie.NAME);
        assertEquals(0, cleared.getMaxAge());
        assertEquals("/api", cleared.getPath());
    }

    private MockHttpServletResponse signIn() throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isNoContent()).andReturn().getResponse();
    }
}
