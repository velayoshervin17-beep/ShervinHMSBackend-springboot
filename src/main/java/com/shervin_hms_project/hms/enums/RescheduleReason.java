package com.shervin_hms_project.hms.enums;

/** Why an appointment was moved. OTHER needs a note. */
public enum RescheduleReason {
    PATIENT_REQUEST,
    DOCTOR_UNAVAILABLE,
    SCHEDULE_CONFLICT,
    OTHER
}
