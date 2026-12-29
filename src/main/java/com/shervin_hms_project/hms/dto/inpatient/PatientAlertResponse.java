package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.dto.admission.BedLocation;
import com.shervin_hms_project.hms.enums.PatientAlertCategory;
import com.shervin_hms_project.hms.enums.PatientAlertStatus;

import java.time.LocalDateTime;
import java.util.List;

public record PatientAlertResponse(
        Long id,
        Long admissionId,
        Long patientId,
        String patientName,
        BedLocation location,
        PatientAlertCategory category,
        String description,
        String symptoms,
        String vitals,
        String actionsTaken,
        String notes,
        boolean urgent,
        PatientAlertStatus status,
        LocalDateTime reportedAt,
        String reportedBy,
        Long responsibleDoctorId,
        String responsibleDoctor,
        List<AlertEvent> events
) {

    public record AlertEvent(LocalDateTime at, String by, PatientAlertStatus status, String description) {
    }
}
