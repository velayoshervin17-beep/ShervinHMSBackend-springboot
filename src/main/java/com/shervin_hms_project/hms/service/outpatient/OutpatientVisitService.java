package com.shervin_hms_project.hms.service.outpatient;

import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.inpatient.RecordVitalSignRequest;
import com.shervin_hms_project.hms.dto.outpatient.AddOutpatientConsultationRequest;
import com.shervin_hms_project.hms.dto.outpatient.AddOutpatientPrescriptionRequest;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientConsultationResponse;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientHistoryResponse;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientPrescriptionResponse;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientVisitFilter;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientVisitResponse;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientVitalSignResponse;
import com.shervin_hms_project.hms.dto.outpatient.StartOutpatientVisitRequest;

import java.util.List;

public interface OutpatientVisitService {

    PageResponse<OutpatientVisitResponse> search(OutpatientVisitFilter filter, boolean ascending, int page, int size);

    OutpatientVisitResponse start(StartOutpatientVisitRequest request);

    OutpatientVisitResponse get(Long visitId);

    List<OutpatientConsultationResponse> getConsultations(Long visitId);

    OutpatientConsultationResponse addConsultation(Long visitId, AddOutpatientConsultationRequest request);

    List<OutpatientPrescriptionResponse> getPrescriptions(Long visitId);

    OutpatientPrescriptionResponse addPrescription(Long visitId, AddOutpatientPrescriptionRequest request);

    List<OutpatientVitalSignResponse> getVitalSigns(Long visitId);

    OutpatientVitalSignResponse latestVitalSigns(Long visitId);

    OutpatientVitalSignResponse addVitalSigns(Long visitId, RecordVitalSignRequest request);

    OutpatientVisitResponse complete(Long visitId);

    /** All OPD visits, consultation notes and prescriptions of one patient, newest first. */
    OutpatientHistoryResponse patientHistory(Long patientId);
}
