package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.MedicalHistoryType;

public record MedicalHistoryResponse(
        Long id,
        Long patientId,
        MedicalHistoryType type,
        String condition,
        String since,
        String notes,
        Long recordedByUserId,
        String recordedBy
) {
}
