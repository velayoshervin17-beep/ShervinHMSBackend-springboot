package com.shervin_hms_project.hms.security.ratelimit;

import com.shervin_hms_project.hms.exception.HmsDomainException;
import lombok.Getter;

import static org.springframework.http.HttpStatus.TOO_MANY_REQUESTS;

@Getter
public class RateLimitExceededException extends HmsDomainException {

    private final long retryAfterSeconds;

    public RateLimitExceededException(String reason, long retryAfterSeconds) {
        super(TOO_MANY_REQUESTS, reason);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
