package com.shervin_hms_project.hms.controller.inpatient;

import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.inpatient.PatientAlertNoteRequest;
import com.shervin_hms_project.hms.dto.inpatient.PatientAlertResponse;
import com.shervin_hms_project.hms.dto.inpatient.ReportPatientAlertRequest;
import com.shervin_hms_project.hms.enums.PatientAlertStatus;
import com.shervin_hms_project.hms.service.inpatient.PatientAlertService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class PatientAlertController {

    private final PatientAlertService patientAlertService;

    @PostMapping("/api/admissions/{admissionId}/patient-alerts")
    @PreAuthorize("@rbac.can('PATIENT_ALERTS', 'WRITE')")
    public ResponseEntity<PatientAlertResponse> report(
            @PathVariable Long admissionId,
            @Valid @RequestBody ReportPatientAlertRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(patientAlertService.report(admissionId, request));
    }

    @GetMapping("/api/admissions/{admissionId}/patient-alerts")
    @PreAuthorize("@rbac.can('PATIENT_ALERTS', 'VIEW')")
    public List<PatientAlertResponse> getByAdmission(@PathVariable Long admissionId) {
        return patientAlertService.getByAdmission(admissionId);
    }

    @GetMapping("/api/patient-alerts")
    @PreAuthorize("@rbac.can('PATIENT_ALERTS', 'VIEW')")
    public PageResponse<PatientAlertResponse> search(
            @RequestParam(required = false) List<PatientAlertStatus> status,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return patientAlertService.search(status, doctorId, page, size);
    }

    @GetMapping("/api/patient-alerts/{alertId}")
    @PreAuthorize("@rbac.can('PATIENT_ALERTS', 'VIEW')")
    public PatientAlertResponse get(@PathVariable Long alertId) {
        return patientAlertService.get(alertId);
    }

    @PostMapping("/api/patient-alerts/{alertId}/acknowledge")
    @PreAuthorize("@rbac.can('PATIENT_ALERTS', 'MANAGE')")
    public PatientAlertResponse acknowledge(@PathVariable Long alertId) {
        return patientAlertService.acknowledge(alertId);
    }

    @PostMapping("/api/patient-alerts/{alertId}/responses")
    @PreAuthorize("@rbac.can('PATIENT_ALERTS', 'WRITE')")
    public PatientAlertResponse respond(
            @PathVariable Long alertId,
            @Valid @RequestBody PatientAlertNoteRequest request) {
        return patientAlertService.respond(alertId, request);
    }

    @PostMapping("/api/patient-alerts/{alertId}/resolve")
    @PreAuthorize("@rbac.can('PATIENT_ALERTS', 'WRITE')")
    public PatientAlertResponse resolve(
            @PathVariable Long alertId,
            @Valid @RequestBody PatientAlertNoteRequest request) {
        return patientAlertService.resolve(alertId, request);
    }
}
