package com.shervin_hms_project.hms.security;

import com.shervin_hms_project.hms.exception.HmsDomainException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.Set;

/** Someone who still has the default password can only see their own account and change the password. */
@Component
public class PasswordChangeFilter extends OncePerRequestFilter {

    private static final Set<String> ALLOWED = Set.of("/api/me", "/api/me/password", "/api/auth/login", "/api/auth/logout");

    private final HandlerExceptionResolver exceptionResolver;

    public PasswordChangeFilter(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
        this.exceptionResolver = exceptionResolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal
                && principal.isMustChangePassword() && !ALLOWED.contains(request.getRequestURI())) {
            exceptionResolver.resolveException(request, response, null,
                    new HmsDomainException(HttpStatus.FORBIDDEN, "Change your password to continue"));
            return;
        }
        filterChain.doFilter(request, response);
    }
}
