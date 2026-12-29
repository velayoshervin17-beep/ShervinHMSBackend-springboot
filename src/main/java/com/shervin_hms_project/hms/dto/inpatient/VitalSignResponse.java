package com.shervin_hms_project.hms.dto.inpatient;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record VitalSignResponse(
        Long id,
        Long admissionId,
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
        Long recordedByUserId,
        String recordedBy
) {
}
