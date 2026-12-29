package com.shervin_hms_project.hms.dto.nursing;

/** The shift and ward of one day. Without a shift the nurse is off that day. */
public record NurseDayRequest(String shift, Long wardId) {
}
