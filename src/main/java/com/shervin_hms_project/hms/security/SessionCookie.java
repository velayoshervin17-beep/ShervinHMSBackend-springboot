package com.shervin_hms_project.hms.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/**
 * Keeps the sign-in token in a cookie. The browser sends it by itself and JavaScript cannot read it.
 * It has no lifetime of its own: it goes when the browser closes, and the token inside expires before that.
 */
@Component
public class SessionCookie {

    public static final String NAME = "HMS_SESSION";

    private final boolean secure;
    private final String sameSite;

    public SessionCookie(@Value("${app.auth.cookie-secure}") boolean secure,
                         @Value("${app.auth.cookie-same-site:Strict}") String sameSite) {
        this.secure = secure;
        this.sameSite = sameSite;
    }

    public ResponseCookie create(String token) {
        return cookie(token).build();
    }

    public ResponseCookie clear() {
        return cookie("").maxAge(0).build();
    }

    public String read(HttpServletRequest request) {
        var cookie = WebUtils.getCookie(request, NAME);
        return cookie == null || cookie.getValue().isBlank() ? null : cookie.getValue();
    }

    private ResponseCookie.ResponseCookieBuilder cookie(String value) {
        // SameSite=None is required for cross-site (frontend on Netlify, backend on another domain) and must be Secure.
        String site = sameSite == null ? "Strict" : sameSite.trim();
        boolean secureFlag = secure || "None".equalsIgnoreCase(site);
        return ResponseCookie.from(NAME, value).httpOnly(true).secure(secureFlag).sameSite(site).path("/api");
    }
}
