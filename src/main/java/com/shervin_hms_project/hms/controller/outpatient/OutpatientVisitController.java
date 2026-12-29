package com.shervin_hms_project.hms.controller.outpatient;

import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.inpatient.RecordVitalSignRequest;
import com.shervin_hms_project.hms.dto.outpatient.AddOutpatientConsultationRequest;
import com.shervin_hms_project.hms.dto.outpatient.AddOutpatientPrescriptionRequest;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientConsultationResponse;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientPrescriptionResponse;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientVisitFilter;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientVisitResponse;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientVitalSignResponse;
import com.shervin_hms_project.hms.dto.outpatient.StartOutpatientVisitRequest;
import com.shervin_hms_project.hms.service.outpatient.OutpatientVisitService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/outpatient-visits")
@RequiredArgsConstructor
public class OutpatientVisitController {

    private final OutpatientVisitService outpatientVisitService;

    @GetMapping
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'VIEW')")
    public PageResponse<OutpatientVisitResponse> search(
            @ModelAttribute OutpatientVisitFilter filter,
            @RequestParam(defaultValue = "false") boolean ascending,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return outpatientVisitService.search(filter, ascending, page, size);
    }

    @PostMapping
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'WRITE')")
    public ResponseEntity<OutpatientVisitResponse> start(@Valid @RequestBody StartOutpatientVisitRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(outpatientVisitService.start(request));
    }

    @GetMapping("/{visitId}")
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'VIEW')")
    public OutpatientVisitResponse get(@PathVariable Long visitId) {
        return outpatientVisitService.get(visitId);
    }

    @GetMapping("/{visitId}/consultations")
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'VIEW')")
    public List<OutpatientConsultationResponse> getConsultations(@PathVariable Long visitId) {
        return outpatientVisitService.getConsultations(visitId);
    }

    @PostMapping("/{visitId}/consultations")
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'WRITE')")
    public ResponseEntity<OutpatientConsultationResponse> addConsultation(
            @PathVariable Long visitId, @Valid @RequestBody AddOutpatientConsultationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(outpatientVisitService.addConsultation(visitId, request));
    }

    @GetMapping("/{visitId}/prescriptions")
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'VIEW')")
    public List<OutpatientPrescriptionResponse> getPrescriptions(@PathVariable Long visitId) {
        return outpatientVisitService.getPrescriptions(visitId);
    }

    @PostMapping("/{visitId}/prescriptions")
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'WRITE')")
    public ResponseEntity<OutpatientPrescriptionResponse> addPrescription(
            @PathVariable Long visitId, @Valid @RequestBody AddOutpatientPrescriptionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(outpatientVisitService.addPrescription(visitId, request));
    }

    @GetMapping("/{visitId}/vital-signs")
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'VIEW')")
    public List<OutpatientVitalSignResponse> getVitalSigns(@PathVariable Long visitId) {
        return outpatientVisitService.getVitalSigns(visitId);
    }

    @GetMapping("/{visitId}/vital-signs/latest")
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'VIEW')")
    public OutpatientVitalSignResponse latestVitalSigns(@PathVariable Long visitId) {
        return outpatientVisitService.latestVitalSigns(visitId);
    }

    @PostMapping("/{visitId}/vital-signs")
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'WRITE')")
    public ResponseEntity<OutpatientVitalSignResponse> addVitalSigns(
            @PathVariable Long visitId, @Valid @RequestBody RecordVitalSignRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(outpatientVisitService.addVitalSigns(visitId, request));
    }

    @PostMapping("/{visitId}/complete")
    @PreAuthorize("@rbac.can('OUTPATIENT_VISITS', 'WRITE')")
    public OutpatientVisitResponse complete(@PathVariable Long visitId) {
        return outpatientVisitService.complete(visitId);
    }
}
