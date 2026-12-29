package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.inpatient.PatientAlertNoteRequest;
import com.shervin_hms_project.hms.dto.inpatient.PatientAlertResponse;
import com.shervin_hms_project.hms.dto.inpatient.ReportPatientAlertRequest;
import com.shervin_hms_project.hms.enums.PatientAlertStatus;

import java.util.List;

public interface PatientAlertService {

    PatientAlertResponse report(Long admissionId, ReportPatientAlertRequest request);

    PatientAlertResponse acknowledge(Long alertId);

    PatientAlertResponse respond(Long alertId, PatientAlertNoteRequest request);

    PatientAlertResponse resolve(Long alertId, PatientAlertNoteRequest request);

    PatientAlertResponse get(Long alertId);

    List<PatientAlertResponse> getByAdmission(Long admissionId);

    /** Newest first. Empty filters are ignored. */
    PageResponse<PatientAlertResponse> search(List<PatientAlertStatus> statuses, Long doctorId, int page, int size);
}
