package com.shervin_hms_project.hms.dto.scheduling;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;
import java.util.Set;

public record CreatePhysicianScheduleRequest(
        @NotEmpty Set<String> days,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime,
        @NotNull @Min(1) @Max(480) Integer slotMinutes,
        String room,
        Boolean active
) {
}
