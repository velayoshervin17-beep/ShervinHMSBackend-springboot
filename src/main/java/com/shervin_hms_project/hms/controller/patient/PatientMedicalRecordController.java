package com.shervin_hms_project.hms.controller.patient;

import com.shervin_hms_project.hms.dto.patient.MedicalHistoryRequest;
import com.shervin_hms_project.hms.dto.patient.MedicalHistoryResponse;
import com.shervin_hms_project.hms.dto.patient.PatientAllergyRequest;
import com.shervin_hms_project.hms.dto.patient.PatientAllergyResponse;
import com.shervin_hms_project.hms.dto.patient.PatientFlagRequest;
import com.shervin_hms_project.hms.dto.patient.PatientFlagResponse;
import com.shervin_hms_project.hms.service.patient.PatientMedicalRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/patients/{patientId}")
@RequiredArgsConstructor
public class PatientMedicalRecordController {

    private final PatientMedicalRecordService medicalRecordService;

    @GetMapping("/allergies")
    @PreAuthorize("@rbac.can('MEDICAL_RECORDS', 'VIEW')")
    public List<PatientAllergyResponse> getAllergies(
            @PathVariable Long patientId,
            @RequestParam(defaultValue = "false") boolean includeInactive) {
        return medicalRecordService.getAllergies(patientId, includeInactive);
    }

    @PostMapping("/allergies")
    @PreAuthorize("@rbac.can('MEDICAL_RECORDS', 'WRITE')")
    public ResponseEntity<PatientAllergyResponse> addAllergy(
            @PathVariable Long patientId,
            @Valid @RequestBody PatientAllergyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(medicalRecordService.addAllergy(patientId, request));
    }

    @PutMapping("/allergies/{allergyId}")
    @PreAuthorize("@rbac.can('MEDICAL_RECORDS', 'WRITE')")
    public PatientAllergyResponse updateAllergy(
            @PathVariable Long patientId,
            @PathVariable Long allergyId,
            @Valid @RequestBody PatientAllergyRequest request) {
        return medicalRecordService.updateAllergy(patientId, allergyId, request);
    }

    @GetMapping("/flags")
    @PreAuthorize("@rbac.can('MEDICAL_RECORDS', 'VIEW')")
    public List<PatientFlagResponse> getFlags(
            @PathVariable Long patientId,
            @RequestParam(defaultValue = "false") boolean includeInactive) {
        return medicalRecordService.getFlags(patientId, includeInactive);
    }

    @PostMapping("/flags")
    @PreAuthorize("@rbac.can('MEDICAL_RECORDS', 'WRITE')")
    public ResponseEntity<PatientFlagResponse> addFlag(
            @PathVariable Long patientId,
            @Valid @RequestBody PatientFlagRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(medicalRecordService.addFlag(patientId, request));
    }

    @PutMapping("/flags/{flagId}")
    @PreAuthorize("@rbac.can('MEDICAL_RECORDS', 'WRITE')")
    public PatientFlagResponse updateFlag(
            @PathVariable Long patientId,
            @PathVariable Long flagId,
            @Valid @RequestBody PatientFlagRequest request) {
        return medicalRecordService.updateFlag(patientId, flagId, request);
    }

    @GetMapping("/medical-history")
    @PreAuthorize("@rbac.can('MEDICAL_RECORDS', 'VIEW')")
    public List<MedicalHistoryResponse> getMedicalHistory(@PathVariable Long patientId) {
        return medicalRecordService.getMedicalHistory(patientId);
    }

    @PostMapping("/medical-history")
    @PreAuthorize("@rbac.can('MEDICAL_RECORDS', 'WRITE')")
    public ResponseEntity<MedicalHistoryResponse> addMedicalHistory(
            @PathVariable Long patientId,
            @Valid @RequestBody MedicalHistoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(medicalRecordService.addMedicalHistory(patientId, request));
    }

    @PutMapping("/medical-history/{historyId}")
    @PreAuthorize("@rbac.can('MEDICAL_RECORDS', 'WRITE')")
    public MedicalHistoryResponse updateMedicalHistory(
            @PathVariable Long patientId,
            @PathVariable Long historyId,
            @Valid @RequestBody MedicalHistoryRequest request) {
        return medicalRecordService.updateMedicalHistory(patientId, historyId, request);
    }
}
