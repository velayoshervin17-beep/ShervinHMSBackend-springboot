package com.shervin_hms_project.hms.dto.nursing;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.Map;

/** days maps MON to SUN to AM, PM or NT. A day left out is a day off. */
public record NurseScheduleRequest(
        @NotNull Long wardId,
        @NotNull LocalDate startsOn,
        @NotEmpty(message = "Choose at least one working day") Map<String, String> days
) {
}
