package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.PatientIdType;

/** What the form needs to help while typing: spaces and hyphens do not count, and pattern is a regular expression. */
public record PatientIdTypeResponse(
        PatientIdType code,
        String label,
        boolean primary,
        int maxLength,
        String pattern,
        String rule,
        String hint
) {
}
