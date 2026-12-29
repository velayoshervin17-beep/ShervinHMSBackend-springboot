package com.shervin_hms_project.hms.dto.scheduling;

import java.time.LocalTime;
import java.util.Set;

public record PhysicianScheduleResponse(
        Long id,
        Long doctorProfileId,
        Set<String> days,
        LocalTime startTime,
        LocalTime endTime,
        Integer slotMinutes,
        String room,
        boolean active
) {
}
