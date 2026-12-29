package com.shervin_hms_project.hms.audit;

import com.shervin_hms_project.hms.config.RequestCorrelationFilter;
import com.shervin_hms_project.hms.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

/** Resolves actor/request context for audit and security event records. */
@Component
public class AuditContext {

    public UserPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        return authentication.getPrincipal() instanceof UserPrincipal principal ? principal : null;
    }

    public Long currentUserId() {
        UserPrincipal principal = currentPrincipal();
        return principal == null ? null : principal.getId();
    }

    public String currentUsername() {
        UserPrincipal principal = currentPrincipal();
        return principal == null ? null : principal.getEmail();
    }

    public String ipAddress() {
        HttpServletRequest request = request();
        if (request == null) {
            return null;
        }

        String forwarded = firstNonBlank(request.getHeader("X-Forwarded-For"), request.getHeader("X-Real-IP"));
        if (forwarded != null) {
            int comma = forwarded.indexOf(',');
            return truncate(comma >= 0 ? forwarded.substring(0, comma) : forwarded, 64);
        }
        return truncate(request.getRemoteAddr(), 64);
    }

    public String userAgent() {
        HttpServletRequest request = request();
        return request == null ? null : truncate(request.getHeader("User-Agent"), 2000);
    }

    public String correlationId() {
        HttpServletRequest request = request();

        String correlationId = null;
        if (request != null) {
            Object attribute = request.getAttribute(RequestCorrelationFilter.CORRELATION_ID_ATTRIBUTE);
            if (attribute instanceof String value && !value.isBlank()) {
                correlationId = value;
            }
        }

        correlationId = firstNonBlank(correlationId, MDC.get(RequestCorrelationFilter.MDC_CORRELATION_ID));
        if (request != null) {
            correlationId = firstNonBlank(correlationId, request.getHeader(RequestCorrelationFilter.HEADER_NAME));
        }
        return truncate(firstNonBlank(correlationId, UUID.randomUUID().toString()), 100);
    }

    private HttpServletRequest request() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            return servletAttributes.getRequest();
        }
        return null;
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return second;
    }

    public static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
