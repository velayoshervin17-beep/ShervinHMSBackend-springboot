package com.shervin_hms_project.hms.service.admission;

import com.shervin_hms_project.hms.dto.admission.DischargeOrderResponse;
import com.shervin_hms_project.hms.dto.admission.RequestDischargeRequest;
import com.shervin_hms_project.hms.dto.admission.UpdateDischargeChecklistRequest;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.Discharge;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.DischargeStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.notification.event.DischargeRequestedEvent;
import com.shervin_hms_project.hms.repository.DischargeRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.service.inpatient.InpatientRecordSupport;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.TextValues;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class DischargeOrderServiceImpl implements DischargeOrderService {

    private static final String MODULE = "DISCHARGES";

    private final DischargeRepository dischargeRepository;
    private final InpatientRecordSupport support;
    private final CurrentUserService currentUserService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public DischargeOrderResponse request(Long admissionId, RequestDischargeRequest request) {
        Admission admission = support.lockActiveAdmission(admissionId);
        DoctorProfile doctor = currentUserService.requireResponsibleDoctor(request.doctorProfileId());
        User user = currentUserService.requireUser();

        Discharge discharge = dischargeRepository.findByAdmissionId(admissionId).orElse(null);
        boolean isNew = discharge == null;
        if (isNew) {
            discharge = Discharge.builder()
                    .admission(admission)
                    .requestedAt(LocalDateTime.now())
                    .build();
        }
        discharge.setRequestingDoctor(doctor);
        discharge.setRequestedBy(user);
        discharge.setDiagnosis(request.diagnosis().trim());
        discharge.setInstructions(request.instructions().trim());
        discharge.setFollowUp(TextValues.trimToNull(request.followUp()));
        discharge.setMedicationInstructions(TextValues.trimToNull(request.medicationInstructions()));
        discharge.setDischargeDate(request.dischargeDate());
        Discharge saved = dischargeRepository.save(discharge);

        support.audit(MODULE, isNew ? "REQUEST_DISCHARGE" : "UPDATE_DISCHARGE_REQUEST", "DISCHARGE", saved.getId(),
                admission, Map.of(), Map.of("doctorProfileId", doctor.getId(), "status", saved.getStatus().name()));
        if (isNew) {
            eventPublisher.publishEvent(new DischargeRequestedEvent(
                    admissionId, admission.getAdmissionNo(), user.getId()));
        }
        return toResponse(saved);
    }

    @Override
    @Transactional
    public DischargeOrderResponse updateChecklist(Long admissionId, UpdateDischargeChecklistRequest request) {
        Admission admission = support.lockActiveAdmission(admissionId);
        Discharge discharge = findDischarge(admissionId);
        Map<String, Object> oldValues = checklistValues(discharge);
        if (request.summary() != null) {
            discharge.setSummaryDone(request.summary());
        }
        if (request.reconciliation() != null) {
            discharge.setReconciliationDone(request.reconciliation());
        }
        if (request.instructions() != null) {
            discharge.setInstructionsDone(request.instructions());
        }
        if (request.followUp() != null) {
            discharge.setFollowUpDone(request.followUp());
        }
        if (request.clearance() != null) {
            discharge.setClearanceDone(request.clearance());
        }
        Discharge saved = dischargeRepository.save(discharge);

        support.audit(MODULE, "UPDATE_DISCHARGE_CHECKLIST", "DISCHARGE", saved.getId(), admission,
                oldValues, checklistValues(saved));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public DischargeOrderResponse get(Long admissionId) {
        support.findAdmission(admissionId);
        return toResponse(findDischarge(admissionId));
    }

    private Discharge findDischarge(Long admissionId) {
        return dischargeRepository.findByAdmissionId(admissionId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "The doctor has not requested a discharge yet"));
    }

    private Map<String, Object> checklistValues(Discharge discharge) {
        return Map.of(
                "summary", discharge.getSummaryDone(),
                "reconciliation", discharge.getReconciliationDone(),
                "instructions", discharge.getInstructionsDone(),
                "followUp", discharge.getFollowUpDone(),
                "clearance", discharge.getClearanceDone());
    }

    private DischargeOrderResponse toResponse(Discharge discharge) {
        return new DischargeOrderResponse(
                discharge.getId(),
                discharge.getAdmission().getId(),
                discharge.getRequestingDoctor().getId(),
                PersonNames.of(discharge.getRequestingDoctor().getEmployee()),
                discharge.getRequestedAt(),
                discharge.getDiagnosis(),
                discharge.getInstructions(),
                discharge.getFollowUp(),
                discharge.getMedicationInstructions(),
                discharge.getDischargeDate(),
                discharge.getStatus(),
                new DischargeOrderResponse.Checklist(
                        true,
                        discharge.getSummaryDone(),
                        discharge.getReconciliationDone(),
                        discharge.getInstructionsDone(),
                        discharge.getFollowUpDone(),
                        discharge.getClearanceDone()),
                discharge.getStatus() == DischargeStatus.REQUESTED && discharge.isChecklistComplete(),
                PersonNames.of(discharge.getApprovedBy()),
                discharge.getApprovedAt()
        );
    }
}
