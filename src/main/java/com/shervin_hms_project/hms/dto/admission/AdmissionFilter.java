package com.shervin_hms_project.hms.dto.admission;

import com.shervin_hms_project.hms.enums.AdmissionStatus;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

/** Every filter is optional. patientId may be given more than once. q searches the patient's name and number and the admission number. */
public record AdmissionFilter(
        String q,
        AdmissionStatus status,
        List<Long> patientId,
        Long doctorId,
        Long nurseId,
        Long departmentId,
        Long wardId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate admittedOn
) {
}
