package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.SaveTreatmentPlanRequest;
import com.shervin_hms_project.hms.dto.inpatient.TreatmentPlanResponse;

import java.util.List;

public interface TreatmentPlanService {

    TreatmentPlanResponse save(Long admissionId, SaveTreatmentPlanRequest request);

    List<TreatmentPlanResponse> getVersions(Long admissionId);
}
