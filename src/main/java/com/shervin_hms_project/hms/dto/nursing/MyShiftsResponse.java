package com.shervin_hms_project.hms.dto.nursing;

import com.shervin_hms_project.hms.dto.admission.BedLocation;

import java.time.LocalDate;
import java.util.List;

/** The coming days of the signed-in nurse, with the patients of each shift. */
public record MyShiftsResponse(boolean scheduled, List<Day> days) {

    public record Day(LocalDate date, boolean away, List<Shift> shifts) {
    }

    /** ward is null for a shift the nurse only works because of the patients in it. */
    public record Shift(String shift, String ward, List<ShiftPatient> patients) {
    }

    /** coveringFor is the nurse who usually has the patient, or null. */
    public record ShiftPatient(Long admissionId, String patient, BedLocation location, boolean cover, String coveringFor) {
    }
}
