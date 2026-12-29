package com.shervin_hms_project.hms.dto.outpatient;

import java.time.LocalDateTime;

public record OutpatientPrescriptionResponse(
        Long id,
        Long visitId,
        String visitNo,
        Long patientId,
        String medicationName,
        String dose,
        String unit,
        String route,
        String frequency,
        String duration,
        String instructions,
        String prescribingDoctor,
        LocalDateTime prescribedAt
) {
}
