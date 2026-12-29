package com.shervin_hms_project.hms.dto.outpatient;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OutpatientVitalSignResponse(
        Long id,
        Long visitId,
        LocalDateTime recordedAt,
        String bloodPressure,
        Integer systolic,
        Integer diastolic,
        Integer heartRate,
        Integer respiratoryRate,
        BigDecimal temperature,
        Integer spo2,
        Integer painScore,
        BigDecimal weightKg,
        String notes,
        String recordedBy
) {
}
