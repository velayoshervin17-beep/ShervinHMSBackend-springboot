package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.CareActivity;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.enums.CareActivityStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.AdmissionRepository;
import com.shervin_hms_project.hms.repository.CareActivityRepository;
import com.shervin_hms_project.hms.util.TextValues;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/** Rules shared by every record that belongs to an admission. */
@Component
@RequiredArgsConstructor
public class InpatientRecordSupport {

    private final AdmissionRepository admissionRepository;
    private final CareActivityRepository careActivityRepository;
    private final AuditService auditService;

    public Admission findAdmission(Long admissionId) {
        return admissionRepository.findById(admissionId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Admission not found"));
    }

    /**
     * Loads the admission for a clinical write. The row lock keeps a record from being added
     * while the same admission is being discharged, and stops two writes racing each other.
     */
    public Admission lockActiveAdmission(Long admissionId) {
        Admission admission = admissionRepository.findByIdForUpdate(admissionId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Admission not found"));
        if (admission.getStatus() != AdmissionStatus.ADMITTED) {
            throw new HmsDomainException(CONFLICT, "This admission is closed; its records are read-only");
        }
        return admission;
    }

    public CareActivity addActivity(Admission admission, User user, LocalDateTime performedAt,
                                    String activity, String notes, CareActivityStatus status) {
        return careActivityRepository.save(CareActivity.builder()
                .admission(admission)
                .performedBy(user)
                .performedAt(performedAt)
                .activity(activity)
                .notes(TextValues.trimToNull(notes))
                .status(status)
                .build());
    }

    public void audit(String module, String action, String entityType, Long entityId, Admission admission,
                      Map<String, Object> oldValues, Map<String, Object> newValues) {
        auditService.log(AuditLogRequest.builder()
                .module(module)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .description(action + " for admission " + admission.getAdmissionNo())
                .oldValues(oldValues)
                .newValues(newValues)
                .build());
    }
}
