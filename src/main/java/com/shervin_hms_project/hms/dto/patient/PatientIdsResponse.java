package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.PatientIdType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** complete is true once the main ID is saved. maskedNumber shows only the last 4 characters. */
public record PatientIdsResponse(boolean complete, List<PatientIdResponse> ids) {

    public record PatientIdResponse(
            int slot,
            PatientIdType type,
            String label,
            boolean primary,
            String maskedNumber,
            UUID documentId,
            LocalDateTime consentedAt,
            String consentRecordedBy
    ) {
    }
}
