package com.shervin_hms_project.hms.service.patient;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.patient.ClinicalRecordRequest;
import com.shervin_hms_project.hms.dto.patient.ClinicalRecordResponse;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.ClinicalRecord;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.AdmissionRepository;
import com.shervin_hms_project.hms.repository.ClinicalRecordRepository;
import com.shervin_hms_project.hms.repository.PatientRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.security.RbacPermissionEvaluator;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/** Clinical notes. A saved note is never changed; a correction is a new note. */
@Service
@RequiredArgsConstructor
public class ClinicalRecordService {

    private final ClinicalRecordRepository clinicalRecordRepository;
    private final PatientRepository patientRepository;
    private final AdmissionRepository admissionRepository;
    private final CurrentUserService currentUserService;
    private final RbacPermissionEvaluator rbac;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<ClinicalRecordResponse> getRecords(Long patientId) {
        if (!patientRepository.existsById(patientId)) {
            throw new HmsDomainException(NOT_FOUND, "Patient not found");
        }
        return clinicalRecordRepository.findByPatientIdOrderByRecordedAtDescIdDesc(patientId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public ClinicalRecordResponse add(Long patientId, ClinicalRecordRequest request) {
        // Nurses may add allergies and history with the same permission, but these notes are the doctor's.
        if (!currentUserService.isActiveDoctor() && !rbac.can("MEDICAL_RECORDS", "MANAGE")) {
            throw new HmsDomainException(FORBIDDEN, "Only a doctor can add a clinical record");
        }
        Admission admission = admissionRepository.findById(request.admissionId())
                .filter(found -> found.getPatient().getId().equals(patientId))
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Admission not found for this patient"));
        if (admission.getStatus() != AdmissionStatus.ADMITTED) {
            throw new HmsDomainException(CONFLICT, "This admission is closed");
        }
        ClinicalRecord saved = clinicalRecordRepository.save(ClinicalRecord.builder()
                .patient(admission.getPatient())
                .admission(admission)
                .type(request.type())
                .note(request.note().trim())
                .recordedAt(LocalDateTime.now())
                .author(currentUserService.requireUser())
                .build());

        auditService.log(AuditLogRequest.builder()
                .module("MEDICAL_RECORDS")
                .action("ADD_CLINICAL_RECORD")
                .entityType("CLINICAL_RECORD")
                .entityId(saved.getId())
                .description("Added a clinical record for patient " + admission.getPatient().getPatientNo())
                .newValues(Map.of("type", saved.getType().name(), "admissionId", admission.getId()))
                .build());
        return toResponse(saved);
    }

    private ClinicalRecordResponse toResponse(ClinicalRecord record) {
        return new ClinicalRecordResponse(record.getId(), record.getAdmission().getId(), record.getAdmission().getAdmissionNo(),
                record.getType(), record.getNote(), record.getRecordedAt(), PersonNames.of(record.getAuthor()));
    }
}
