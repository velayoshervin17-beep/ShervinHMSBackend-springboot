package com.shervin_hms_project.hms.enums;

/** Clock-based state of a dose that has not been recorded yet. Calculated on read, never stored. */
public enum DoseState {
    UPCOMING,
    DUE,
    OVERDUE,
    ON_HOLD,
    RECORDED
}
