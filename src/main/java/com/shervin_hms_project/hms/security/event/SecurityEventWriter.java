package com.shervin_hms_project.hms.security.event;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class SecurityEventWriter {

    private final SecurityEventRepository securityEventRepository;

    /** Security events should persist even when authentication fails and the request aborts. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(SecurityEvent event) {
        securityEventRepository.save(event);
    }
}
