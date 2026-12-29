package com.shervin_hms_project.hms.dto.scheduling;

import java.time.LocalDateTime;

/**
 * One step in the life of an appointment. event is BOOKED, EDITED, LINKED, RESCHEDULED or the status it changed to.
 * by is null when a guest booked online.
 */
public record AppointmentHistoryResponse(String event, String by, LocalDateTime at) {
}
