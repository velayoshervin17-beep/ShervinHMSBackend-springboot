package com.shervin_hms_project.hms.dto.admission;

import com.shervin_hms_project.hms.enums.AdmissionPriority;
import com.shervin_hms_project.hms.enums.LevelOfCare;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A doctor always requests as themselves. Other permitted users name the requesting doctor. */
public record CreateAdmissionRequestRequest(
        @NotNull Long patientId,
        Long requestingDoctorId,
        @NotNull Long departmentId,
        @Size(max = 4000) String reason,
        AdmissionPriority priority,
        @Size(max = 4000) String provisionalDiagnosis,
        Long requestedWardId,
        LevelOfCare levelOfCare,
        @Size(max = 4000) String instructions
) {
}
