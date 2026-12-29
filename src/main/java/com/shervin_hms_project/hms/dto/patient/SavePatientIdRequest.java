package com.shervin_hms_project.hms.dto.patient;

import com.shervin_hms_project.hms.enums.PatientIdType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * number may be left out to keep the saved one, as long as the type stays the same.
 * documentId is the picture: an uploaded one, the one already saved, or null for none.
 */
public record SavePatientIdRequest(
        @NotNull PatientIdType type,
        @Size(max = 60) String number,
        UUID documentId,
        Boolean agreed
) {
}
