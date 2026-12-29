package com.shervin_hms_project.hms.dto.admission;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record AssignNurseRequest(
        @NotNull Long nurseProfileId,
        /** AM, PM, NT, or nothing for every shift the nurse works. */
        String shift,
        /** The first day, or nothing for now. */
        LocalDate startsOn
) {
}
