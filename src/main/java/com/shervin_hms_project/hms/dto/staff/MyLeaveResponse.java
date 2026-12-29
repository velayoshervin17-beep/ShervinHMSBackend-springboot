package com.shervin_hms_project.hms.dto.staff;

import com.shervin_hms_project.hms.enums.StaffAbsenceStatus;
import com.shervin_hms_project.hms.enums.StaffAbsenceType;

import java.time.LocalDate;

public record MyLeaveResponse(Long id, StaffAbsenceType type, LocalDate firstDay, LocalDate lastDay, String note,
                              StaffAbsenceStatus status, String declineReason) {
}
