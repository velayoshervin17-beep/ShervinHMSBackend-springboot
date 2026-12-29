package com.shervin_hms_project.hms.dto.document;

import com.shervin_hms_project.hms.enums.DocumentType;
import jakarta.validation.constraints.NotNull;

public record ChangeDocumentTypeRequest(Long patientId, Long employeeId, @NotNull DocumentType type) {
}
