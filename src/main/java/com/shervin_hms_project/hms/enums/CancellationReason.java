package com.shervin_hms_project.hms.enums;

/** Why an appointment was cancelled. OTHER needs a note. */
public enum CancellationReason {
    PATIENT_REQUEST,
    DOCTOR_UNAVAILABLE,
    PATIENT_NOT_REACHED,
    BOOKED_BY_MISTAKE,
    OTHER
}
