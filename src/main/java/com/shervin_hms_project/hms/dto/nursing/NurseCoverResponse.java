package com.shervin_hms_project.hms.dto.nursing;

import java.time.LocalDate;

public record NurseCoverResponse(Long id, Long admissionId, Long assignmentId, Long nurseProfileId, String nurse,
                                 LocalDate date, String shift, boolean active) {
}
