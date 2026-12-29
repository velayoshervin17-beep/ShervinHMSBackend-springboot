package com.shervin_hms_project.hms.dto.admission;

import com.shervin_hms_project.hms.enums.AdmissionPriority;
import com.shervin_hms_project.hms.enums.AdmissionRequestStatus;
import com.shervin_hms_project.hms.enums.LevelOfCare;

import java.time.LocalDateTime;

public record AdmissionRequestResponse(
        Long id,
        Long patientId,
        Long requestingDoctorId,
        Long departmentId,
        String reason,
        AdmissionPriority priority,
        AdmissionRequestStatus status,
        LocalDateTime requestedAt,
        LocalDateTime decidedAt,
        Long decidedByUserId,
        PatientSummary patient,
        String requestingDoctor,
        String department,
        String provisionalDiagnosis,
        Long requestedWardId,
        String requestedWard,
        LevelOfCare levelOfCare,
        String instructions,
        String decidedBy,
        BedLocation reservedBed,
        Long admissionId,
        String cancelReason
) {
}
