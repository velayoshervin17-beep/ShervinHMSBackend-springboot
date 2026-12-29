package com.shervin_hms_project.hms.service.document;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.audit.AuditStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.PatientRepository;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import static org.springframework.http.HttpStatus.NOT_FOUND;

/**
 * Audit entries about photos, IDs and documents. Each is one sentence that ends with the person's name and number.
 * File names and ID numbers are never written.
 */
@Component
@RequiredArgsConstructor
public class DocumentAudit {

    private final PatientRepository patientRepository;
    private final EmployeeRepository employeeRepository;
    private final AuditService auditService;

    /** For example log(owner, "UPLOAD_FILES", "Uploaded 4 files to") writes "Uploaded 4 files to patient Liza Fernando (PT-000118)". */
    public void log(DocumentOwner owner, String action, String sentence) {
        log(owner, owner.isPatient() ? "PATIENTS" : "STAFF", action, sentence, AuditStatus.SUCCESS);
    }

    public void logId(Long patientId, String action, String sentence) {
        log(DocumentOwner.patient(patientId), "PATIENT_IDS", action, sentence, AuditStatus.SUCCESS);
    }

    public void logFailed(DocumentOwner owner, String action, String sentence) {
        log(owner, owner.isPatient() ? "PATIENTS" : "STAFF", action, sentence, AuditStatus.FAILED);
    }

    /** Fails with "not found" when there is no such patient or employee. */
    public String describe(DocumentOwner owner) {
        if (owner.isPatient()) {
            return patientRepository.findById(owner.patientId())
                    .map(patient -> "patient %s (%s)".formatted(PersonNames.of(patient), patient.getPatientNo()))
                    .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Patient not found"));
        }
        return employeeRepository.findById(owner.employeeId())
                .map(employee -> "employee %s (%s)".formatted(PersonNames.of(employee), employee.getEmployeeNo()))
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Employee not found"));
    }

    private void log(DocumentOwner owner, String module, String action, String sentence, AuditStatus status) {
        auditService.log(AuditLogRequest.builder()
                .module(module)
                .action(action)
                .entityType(owner.isPatient() ? "PATIENT" : "EMPLOYEE")
                .entityId(owner.isPatient() ? owner.patientId() : owner.employeeId())
                .description(sentence + " " + describe(owner))
                .status(status)
                .build());
    }
}
