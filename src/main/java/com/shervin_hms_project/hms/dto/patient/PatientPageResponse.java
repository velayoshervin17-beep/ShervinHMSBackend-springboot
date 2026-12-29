package com.shervin_hms_project.hms.dto.patient;

import java.util.List;

public record PatientPageResponse(
        List<PatientResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
