package com.shervin_hms_project.hms.security.ratelimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;

/**
 * Limits password guessing. Attempts are counted per email and address together, so someone guessing
 * from another computer cannot lock the real owner out.
 */
@Component
public class LoginAttemptLimiter {

    private static final int MAX_EMAIL_LENGTH = 150;

    private final RateLimiter rateLimiter;
    private final int maxAttempts;
    private final Duration window;

    public LoginAttemptLimiter(RateLimiter rateLimiter,
                               @Value("${app.rate-limit.login-attempts}") int maxAttempts,
                               @Value("${app.rate-limit.login-window-minutes}") long windowMinutes) {
        this.rateLimiter = rateLimiter;
        this.maxAttempts = maxAttempts;
        this.window = Duration.ofMinutes(windowMinutes);
    }

    /** Counts the attempt before the password is checked, so parallel guesses are counted too. */
    public void beforeAttempt(String email) {
        long retryAfter = rateLimiter.acquire(key(email), maxAttempts, window);
        if (retryAfter > 0) {
            throw new RateLimitExceededException(
                    "Too many sign-in attempts. Try again in " + Math.ceilDiv(retryAfter, 60L) + " minute(s).", retryAfter);
        }
    }

    public void onSuccess(String email) {
        rateLimiter.reset(key(email));
    }

    private String key(String email) {
        String shortened = email.length() <= MAX_EMAIL_LENGTH ? email : email.substring(0, MAX_EMAIL_LENGTH);
        return "login:" + remoteAddress() + ":" + shortened;
    }

    /** The connection's own address. X-Forwarded-For is not used because any caller can set it. */
    private String remoteAddress() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest().getRemoteAddr()
                : "unknown";
    }
}
