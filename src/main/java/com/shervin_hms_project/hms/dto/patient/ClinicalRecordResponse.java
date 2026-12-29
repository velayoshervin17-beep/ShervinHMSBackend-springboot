package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.ClinicalRecordType;

import java.time.LocalDateTime;

public record ClinicalRecordResponse(
        Long id,
        Long admissionId,
        String admissionNo,
        ClinicalRecordType type,
        String note,
        LocalDateTime recordedAt,
        String author
) {
}
