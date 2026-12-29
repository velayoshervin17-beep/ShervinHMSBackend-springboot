package com.shervin_hms_project.hms.dto.scheduling;

import com.shervin_hms_project.hms.enums.MatchField;
import com.shervin_hms_project.hms.enums.MatchResult;

import java.time.LocalDate;
import java.util.Map;

/** A patient record that may be the guest. Staff decide; nothing is linked by itself. */
public record PatientMatchResponse(
        Long patientId,
        String patientNo,
        String patientName,
        LocalDate dateOfBirth,
        String phone,
        String bloodType,
        int score,
        Map<MatchField, MatchResult> fields
) {
}
