package com.shervin_hms_project.hms.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Domain rule violation. Extends ResponseStatusException so existing advice handles it. */
public class HmsDomainException extends ResponseStatusException {

    public HmsDomainException(HttpStatus status, String reason) {
        super(status, reason);
    }
}
