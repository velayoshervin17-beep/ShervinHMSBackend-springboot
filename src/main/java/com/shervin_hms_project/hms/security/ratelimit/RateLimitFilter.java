package com.shervin_hms_project.hms.security.ratelimit;

import com.shervin_hms_project.hms.security.UserPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.time.Duration;

/** Limits requests per minute: by address for sign-in, by user for everything else. Booking as a guest has a second, lower limit. */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final RateLimiter rateLimiter;
    private final HandlerExceptionResolver exceptionResolver;
    private final int authPerMinute;
    private final int apiPerMinute;
    private final int bookingPerMinute;

    public RateLimitFilter(RateLimiter rateLimiter,
                           @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver,
                           @Value("${app.rate-limit.auth-per-minute}") int authPerMinute,
                           @Value("${app.rate-limit.api-per-minute}") int apiPerMinute,
                           @Value("${app.rate-limit.booking-per-minute}") int bookingPerMinute) {
        this.rateLimiter = rateLimiter;
        this.exceptionResolver = exceptionResolver;
        this.authPerMinute = authPerMinute;
        this.apiPerMinute = apiPerMinute;
        this.bookingPerMinute = bookingPerMinute;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        long retryAfter = request.getRequestURI().startsWith("/api/auth/") && !"/api/auth/logout".equals(request.getRequestURI())
                ? rateLimiter.acquire("auth:" + request.getRemoteAddr(), authPerMinute, WINDOW)
                : rateLimiter.acquire("api:" + caller(request), apiPerMinute, WINDOW);

        if (retryAfter == 0 && "POST".equals(request.getMethod()) && request.getRequestURI().startsWith("/api/public/booking/")) {
            retryAfter = rateLimiter.acquire("booking:" + request.getRemoteAddr(), bookingPerMinute, WINDOW);
        }

        if (retryAfter > 0) {
            exceptionResolver.resolveException(request, response, null, new RateLimitExceededException(
                    "Too many requests. Try again in " + retryAfter + " second(s).", retryAfter));
            return;
        }
        filterChain.doFilter(request, response);
    }

    private String caller(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal
                ? "user:" + principal.getId()
                : "address:" + request.getRemoteAddr();
    }
}
