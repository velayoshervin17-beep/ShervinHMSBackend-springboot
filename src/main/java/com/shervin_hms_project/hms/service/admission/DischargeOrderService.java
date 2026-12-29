package com.shervin_hms_project.hms.service.admission;

import com.shervin_hms_project.hms.dto.admission.DischargeOrderResponse;
import com.shervin_hms_project.hms.dto.admission.RequestDischargeRequest;
import com.shervin_hms_project.hms.dto.admission.UpdateDischargeChecklistRequest;

public interface DischargeOrderService {

    DischargeOrderResponse request(Long admissionId, RequestDischargeRequest request);

    DischargeOrderResponse updateChecklist(Long admissionId, UpdateDischargeChecklistRequest request);

    DischargeOrderResponse get(Long admissionId);
}
