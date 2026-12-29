package com.shervin_hms_project.hms.dto.outpatient;

import com.shervin_hms_project.hms.enums.ClinicalRecordType;

import java.time.LocalDateTime;

public record OutpatientConsultationResponse(
        Long id,
        Long visitId,
        String visitNo,
        Long patientId,
        ClinicalRecordType type,
        String diagnosis,
        String plan,
        String note,
        LocalDateTime recordedAt,
        String author
) {
}
