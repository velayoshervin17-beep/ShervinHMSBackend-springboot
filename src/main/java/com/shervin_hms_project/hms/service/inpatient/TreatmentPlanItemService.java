package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.SaveTreatmentPlanItemRequest;
import com.shervin_hms_project.hms.dto.inpatient.TreatmentPlanItemResponse;

import java.util.List;

public interface TreatmentPlanItemService {

    TreatmentPlanItemResponse create(Long admissionId, SaveTreatmentPlanItemRequest request);

    TreatmentPlanItemResponse update(Long itemId, SaveTreatmentPlanItemRequest request);

    List<TreatmentPlanItemResponse> getByAdmission(Long admissionId);

    /** For an order that did not become a nursing task by itself. */
    TreatmentPlanItemResponse addToNursingTasks(Long itemId);
}
