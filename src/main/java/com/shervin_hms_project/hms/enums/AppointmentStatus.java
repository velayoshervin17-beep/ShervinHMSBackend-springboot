package com.shervin_hms_project.hms.enums;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public enum AppointmentStatus {
    PENDING,
    CONFIRMED,
    CHECKED_IN,
    COMPLETED,
    CANCELLED,
    /** No longer set: a moved appointment is CONFIRMED. Appointments moved before 2026-12-25 may still have it. */
    RESCHEDULED,
    NO_SHOW;

    /** The patient has not arrived yet. */
    public static final Set<AppointmentStatus> WAITING = Collections.unmodifiableSet(EnumSet.of(PENDING, CONFIRMED, RESCHEDULED));
}
