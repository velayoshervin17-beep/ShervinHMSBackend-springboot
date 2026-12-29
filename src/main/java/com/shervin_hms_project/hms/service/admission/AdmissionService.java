package com.shervin_hms_project.hms.service.admission;

import com.shervin_hms_project.hms.dto.admission.AdmissionFilter;
import com.shervin_hms_project.hms.dto.admission.AdmissionResponse;
import com.shervin_hms_project.hms.dto.admission.BedAssignmentResponse;
import com.shervin_hms_project.hms.dto.admission.CreateAdmissionRequest;
import com.shervin_hms_project.hms.dto.admission.DischargeAdmissionRequest;
import com.shervin_hms_project.hms.dto.admission.TransferAdmissionRequest;
import com.shervin_hms_project.hms.dto.common.PageResponse;

import java.util.List;

public interface AdmissionService {

    AdmissionResponse create(CreateAdmissionRequest request);

    AdmissionResponse get(Long admissionId);

    PageResponse<AdmissionResponse> search(AdmissionFilter filter, int page, int size);

    List<BedAssignmentResponse> getBedHistory(Long admissionId);

    AdmissionResponse transfer(Long admissionId, TransferAdmissionRequest request);

    AdmissionResponse discharge(Long admissionId, DischargeAdmissionRequest request);
}
