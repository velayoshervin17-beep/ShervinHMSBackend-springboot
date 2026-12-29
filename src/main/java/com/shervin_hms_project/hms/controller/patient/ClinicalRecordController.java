package com.shervin_hms_project.hms.controller.patient;

import com.shervin_hms_project.hms.dto.patient.ClinicalRecordRequest;
import com.shervin_hms_project.hms.dto.patient.ClinicalRecordResponse;
import com.shervin_hms_project.hms.service.patient.ClinicalRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/patients/{patientId}/clinical-records")
@RequiredArgsConstructor
public class ClinicalRecordController {

    private final ClinicalRecordService clinicalRecordService;

    @GetMapping
    @PreAuthorize("@rbac.can('MEDICAL_RECORDS', 'VIEW')")
    public List<ClinicalRecordResponse> getRecords(@PathVariable Long patientId) {
        return clinicalRecordService.getRecords(patientId);
    }

    @PostMapping
    @PreAuthorize("@rbac.can('MEDICAL_RECORDS', 'WRITE')")
    public ResponseEntity<ClinicalRecordResponse> add(
            @PathVariable Long patientId,
            @Valid @RequestBody ClinicalRecordRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(clinicalRecordService.add(patientId, request));
    }
}
