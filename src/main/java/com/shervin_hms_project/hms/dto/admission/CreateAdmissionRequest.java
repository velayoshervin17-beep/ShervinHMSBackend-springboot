package com.shervin_hms_project.hms.dto.admission;

import com.shervin_hms_project.hms.enums.AdmissionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateAdmissionRequest(
        @NotNull Long patientId,
        Long admissionRequestId,
        @NotNull Long attendingDoctorId,
        @NotNull Long bedId,
        @NotNull Long wardId,
        Long departmentId,
        AdmissionType type,
        @Size(max = 4000) String reason,
        @Size(max = 4000) String provisionalDiagnosis,
        @Size(max = 4000) String instructions
) {
}
