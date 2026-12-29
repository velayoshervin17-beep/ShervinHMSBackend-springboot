package com.shervin_hms_project.hms.controller.outpatient;

import com.shervin_hms_project.hms.dto.outpatient.OutpatientHistoryResponse;
import com.shervin_hms_project.hms.service.outpatient.OutpatientVisitService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** All outpatient visits, notes and prescriptions of one patient, for looking back. */
@RestController
@RequestMapping("/api/patients/{patientId}/outpatient-records")
@RequiredArgsConstructor
public class OutpatientPatientHistoryController {

    private final OutpatientVisitService outpatientVisitService;

    @GetMapping
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'VIEW')")
    public OutpatientHistoryResponse get(@PathVariable Long patientId) {
        return outpatientVisitService.patientHistory(patientId);
    }
}
