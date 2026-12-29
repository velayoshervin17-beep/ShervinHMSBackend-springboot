package com.shervin_hms_project.hms.dto.outpatient;

import java.util.List;

/** Everything a doctor looks back on for one patient, across all outpatient visits. */
public record OutpatientHistoryResponse(
        List<OutpatientVisitResponse> visits,
        List<OutpatientConsultationResponse> consultations,
        List<OutpatientPrescriptionResponse> prescriptions
) {
}
