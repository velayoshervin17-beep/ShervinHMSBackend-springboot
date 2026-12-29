package com.shervin_hms_project.hms.dto.admission;

import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.enums.AdmissionType;

import java.time.LocalDateTime;
import java.util.List;

public record AdmissionResponse(
        Long id,
        String admissionNo,
        Long patientId,
        Long admissionRequestId,
        Long attendingDoctorId,
        Long bedId,
        Long wardId,
        AdmissionStatus status,
        LocalDateTime admittedAt,
        LocalDateTime dischargedAt,
        String dischargeReason,
        Long dischargeAuthorizedByUserId,
        PatientSummary patient,
        String attendingDoctor,
        Long departmentId,
        String department,
        AdmissionType type,
        String reason,
        String provisionalDiagnosis,
        String instructions,
        BedLocation location,
        List<NurseAssignmentResponse> nurses,
        /** Who has the patient in the shift that is on now, with covers in place of nurses who are away. */
        List<String> nursesOnDuty,
        /** The doctor has written the discharge order and the patient has not left yet. */
        boolean dischargeRequested
) {
}
