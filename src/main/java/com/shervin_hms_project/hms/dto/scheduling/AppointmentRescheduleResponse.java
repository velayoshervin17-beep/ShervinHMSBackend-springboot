package com.shervin_hms_project.hms.dto.scheduling;

import com.shervin_hms_project.hms.enums.RescheduleReason;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record AppointmentRescheduleResponse(
        Long id,
        String previousDoctor,
        LocalDate previousDate,
        LocalTime previousTime,
        String newDoctor,
        LocalDate newDate,
        LocalTime newTime,
        RescheduleReason reason,
        String note,
        String rescheduledBy,
        LocalDateTime rescheduledAt
) {
}
