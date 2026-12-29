package com.shervin_hms_project.hms.dto.staff;

import com.shervin_hms_project.hms.enums.StaffAbsenceStatus;
import com.shervin_hms_project.hms.enums.StaffAbsenceType;

import java.time.LocalDate;

/**
 * withoutCover: how many shifts of the nurse's patients have nobody in the next two weeks. toMove: how many booked
 * appointments fall on the doctor's leave. For a request, what they would be once it is approved. Both are 0 once the
 * leave is over, declined or cancelled. mayChange: this user may edit and cancel it.
 */
public record StaffAbsenceResponse(
        Long id,
        Kind kind,
        Long nurseProfileId,
        Long doctorProfileId,
        String name,
        String department,
        StaffAbsenceType type,
        LocalDate firstDay,
        LocalDate lastDay,
        String note,
        StaffAbsenceStatus status,
        String declineReason,
        int withoutCover,
        int toMove,
        boolean mayChange
) {

    public enum Kind {
        NURSE,
        DOCTOR
    }
}
