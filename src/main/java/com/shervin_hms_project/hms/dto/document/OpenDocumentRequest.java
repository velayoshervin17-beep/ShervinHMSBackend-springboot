package com.shervin_hms_project.hms.dto.document;

/** download is true to save the file. Otherwise it is opened. */
public record OpenDocumentRequest(Long patientId, Long employeeId, Boolean download) {
}
