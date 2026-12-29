package com.shervin_hms_project.hms.dto.document;

import com.shervin_hms_project.hms.enums.DocumentType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Files chosen together for one patient or one employee. */
public record UploadRequest(
        Long patientId,
        Long employeeId,
        Long admissionId,
        @NotEmpty List<@Valid @NotNull FileToUpload> files
) {

    public record FileToUpload(
            @NotNull DocumentType type,
            @NotBlank String fileName,
            @NotBlank String contentType,
            long size
    ) {
    }
}
