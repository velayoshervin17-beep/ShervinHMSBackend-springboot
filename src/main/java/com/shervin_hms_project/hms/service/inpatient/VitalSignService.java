package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.RecordVitalSignRequest;
import com.shervin_hms_project.hms.dto.inpatient.VitalSignResponse;

import java.util.List;

public interface VitalSignService {

    VitalSignResponse record(Long admissionId, RecordVitalSignRequest request);

    List<VitalSignResponse> getHistory(Long admissionId);

    VitalSignResponse getLatest(Long admissionId);
}
