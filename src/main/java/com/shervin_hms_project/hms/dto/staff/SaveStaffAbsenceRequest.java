package com.shervin_hms_project.hms.dto.staff;

import com.shervin_hms_project.hms.enums.StaffAbsenceType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Exactly one of nurseProfileId and doctorProfileId. It cannot change once the leave is saved. */
public record SaveStaffAbsenceRequest(
        Long nurseProfileId,
        Long doctorProfileId,
        @NotNull StaffAbsenceType type,
        @NotNull LocalDate firstDay,
        @NotNull LocalDate lastDay,
        @Size(max = 500) String note
) {
}
