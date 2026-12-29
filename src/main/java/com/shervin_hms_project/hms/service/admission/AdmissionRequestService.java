package com.shervin_hms_project.hms.service.admission;

import com.shervin_hms_project.hms.dto.admission.AdmissionRequestFilter;
import com.shervin_hms_project.hms.dto.admission.AdmissionRequestResponse;
import com.shervin_hms_project.hms.dto.admission.CreateAdmissionRequestRequest;
import com.shervin_hms_project.hms.dto.admission.FreeBedsResponse;
import com.shervin_hms_project.hms.dto.common.PageResponse;

public interface AdmissionRequestService {

    AdmissionRequestResponse create(CreateAdmissionRequestRequest request);

    AdmissionRequestResponse reject(Long admissionRequestId);

    FreeBedsResponse freeBeds(Long forRequestId);

    AdmissionRequestResponse reserveBed(Long admissionRequestId, Long bedId);

    AdmissionRequestResponse cancel(Long admissionRequestId, String reason);

    AdmissionRequestResponse get(Long admissionRequestId);

    PageResponse<AdmissionRequestResponse> search(AdmissionRequestFilter filter, int page, int size);
}
