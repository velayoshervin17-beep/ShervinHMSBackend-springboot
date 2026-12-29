package com.shervin_hms_project.hms.dto.staff;

import com.shervin_hms_project.hms.dto.admission.BedLocation;

import java.time.LocalDate;

/** One shift of a patient whose nurse is away. nurse is who has the patient instead, or null when nobody does. */
public record CoverNeed(Long admissionId, String patient, BedLocation location, Long assignmentId, LocalDate date,
                        String shift, Long coverId, Long nurseProfileId, String nurse) {
}
