package com.shervin_hms_project.hms.service.nursing;

import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.util.NursingSchedule;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/** Checks a shift that comes from a request. */
final class ShiftValues {

    private ShiftValues() {
    }

    static void require(String shift) {
        if (shift == null || !NursingSchedule.SHIFTS.contains(shift)) {
            throw new HmsDomainException(BAD_REQUEST, "Choose the morning, afternoon or night shift");
        }
    }

    static String describe(LocalDate date, String shift) {
        return date.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)) + ", " + NursingSchedule.shiftName(shift) + " shift";
    }
}
