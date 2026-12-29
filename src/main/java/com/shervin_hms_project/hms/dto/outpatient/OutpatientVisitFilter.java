package com.shervin_hms_project.hms.dto.outpatient;

import com.shervin_hms_project.hms.enums.OutpatientVisitStatus;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

/** Every filter is optional. from and to filter on the date the visit started. */
public record OutpatientVisitFilter(
        String q,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        List<OutpatientVisitStatus> status,
        Long appointmentId,
        Long doctorId,
        Long patientId,
        String department
) {
}
