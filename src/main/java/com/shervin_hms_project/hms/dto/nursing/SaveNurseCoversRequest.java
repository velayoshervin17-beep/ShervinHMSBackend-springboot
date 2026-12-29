package com.shervin_hms_project.hms.dto.nursing;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/** Saves every entry or none. absenceId is the leave they are for, or null. */
public record SaveNurseCoversRequest(Long absenceId, @NotEmpty @Size(max = 200) List<@Valid Entry> entries) {

    /** assignmentId is the assignment the nurse stands in for, or null when nobody is assigned. */
    public record Entry(@NotNull Long admissionId, Long assignmentId, @NotNull Long nurseProfileId, @NotNull LocalDate date,
                        @NotNull String shift) {
    }
}
