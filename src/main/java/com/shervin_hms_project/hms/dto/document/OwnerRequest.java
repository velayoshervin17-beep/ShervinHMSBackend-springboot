package com.shervin_hms_project.hms.dto.document;

/** Whose file it is: exactly one of the two. */
public record OwnerRequest(Long patientId, Long employeeId) {
}
