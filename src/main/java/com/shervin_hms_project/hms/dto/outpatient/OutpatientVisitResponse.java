package com.shervin_hms_project.hms.dto.outpatient;

import com.shervin_hms_project.hms.enums.OutpatientVisitStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record OutpatientVisitResponse(
        Long id,
        String visitNo,
        Long appointmentId,
        String appointmentNo,
        LocalDate appointmentDate,
        LocalTime appointmentTime,
        Long patientId,
        String patientNo,
        String patientName,
        Long doctorProfileId,
        String doctor,
        String department,
        OutpatientVisitStatus status,
        LocalDateTime startedAt,
        LocalDateTime completedAt
) {
}
