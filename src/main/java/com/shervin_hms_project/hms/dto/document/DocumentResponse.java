package com.shervin_hms_project.hms.dto.document;

import com.shervin_hms_project.hms.enums.DocumentType;

import java.time.LocalDateTime;
import java.util.UUID;

public record DocumentResponse(
        UUID id,
        DocumentType type,
        String fileName,
        String contentType,
        long size,
        Long admissionId,
        String admissionNo,
        LocalDateTime addedAt,
        String addedBy
) {
}
