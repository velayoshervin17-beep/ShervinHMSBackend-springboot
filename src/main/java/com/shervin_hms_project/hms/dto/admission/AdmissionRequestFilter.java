package com.shervin_hms_project.hms.dto.admission;

import com.shervin_hms_project.hms.enums.AdmissionPriority;
import com.shervin_hms_project.hms.enums.AdmissionRequestStatus;

import java.util.List;

/** Every filter is optional. status and patientId may be given more than once. q searches the patient's name and number. */
public record AdmissionRequestFilter(
        String q,
        List<AdmissionRequestStatus> status,
        Long doctorId,
        List<Long> patientId,
        AdmissionPriority priority
) {
}
