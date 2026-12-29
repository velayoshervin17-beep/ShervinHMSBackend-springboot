package com.shervin_hms_project.hms.dto.admission;

import jakarta.validation.constraints.Size;

/** The approving user is taken from the login. */
public record DischargeAdmissionRequest(
        @Size(max = 4000) String reason
) {
}
