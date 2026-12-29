package com.shervin_hms_project.hms.service.patient;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.patient.MedicalHistoryRequest;
import com.shervin_hms_project.hms.dto.patient.MedicalHistoryResponse;
import com.shervin_hms_project.hms.dto.patient.PatientAllergyRequest;
import com.shervin_hms_project.hms.dto.patient.PatientAllergyResponse;
import com.shervin_hms_project.hms.dto.patient.PatientFlagRequest;
import com.shervin_hms_project.hms.dto.patient.PatientFlagResponse;
import com.shervin_hms_project.hms.entity.MedicalHistory;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.entity.PatientAllergy;
import com.shervin_hms_project.hms.entity.PatientFlag;
import com.shervin_hms_project.hms.enums.PatientFlagType;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.MedicalHistoryRepository;
import com.shervin_hms_project.hms.repository.PatientAllergyRepository;
import com.shervin_hms_project.hms.repository.PatientFlagRepository;
import com.shervin_hms_project.hms.repository.PatientRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.TextValues;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class PatientMedicalRecordServiceImpl implements PatientMedicalRecordService {

    private final PatientRepository patientRepository;
    private final PatientAllergyRepository allergyRepository;
    private final PatientFlagRepository flagRepository;
    private final MedicalHistoryRepository medicalHistoryRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    @Override
    @Transactional(readOnly = true)
    public List<PatientAllergyResponse> getAllergies(Long patientId, boolean includeInactive) {
        findPatient(patientId);
        return allergyRepository.findByPatientIdOrderByIdAsc(patientId).stream()
                .filter(allergy -> includeInactive || Boolean.TRUE.equals(allergy.getActive()))
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public PatientAllergyResponse addAllergy(Long patientId, PatientAllergyRequest request) {
        Patient patient = findPatient(patientId);
        PatientAllergy saved = allergyRepository.save(PatientAllergy.builder()
                .patient(patient)
                .allergen(request.allergen().trim())
                .reaction(TextValues.trimToNull(request.reaction()))
                .severity(request.severity())
                .active(!Boolean.FALSE.equals(request.active()))
                .build());

        // The banner tag always follows the allergy, so a recorded allergy cannot be missing from it.
        flagRepository.save(PatientFlag.builder()
                .patient(patient)
                .allergy(saved)
                .type(PatientFlagType.ALLERGY)
                .label(allergyLabel(saved))
                .active(saved.getActive())
                .build());

        audit("ADD_ALLERGY", "PATIENT_ALLERGY", saved.getId(), patient,
                Map.of("severity", saved.getSeverity().name(), "active", saved.getActive()));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public PatientAllergyResponse updateAllergy(Long patientId, Long allergyId, PatientAllergyRequest request) {
        PatientAllergy allergy = allergyRepository.findByIdAndPatientId(allergyId, patientId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Allergy not found"));
        allergy.setAllergen(request.allergen().trim());
        allergy.setReaction(TextValues.trimToNull(request.reaction()));
        allergy.setSeverity(request.severity());
        if (request.active() != null) {
            allergy.setActive(request.active());
        }
        PatientAllergy saved = allergyRepository.save(allergy);

        flagRepository.findByAllergyId(saved.getId()).ifPresent(flag -> {
            flag.setLabel(allergyLabel(saved));
            flag.setActive(saved.getActive());
            flagRepository.save(flag);
        });

        audit("UPDATE_ALLERGY", "PATIENT_ALLERGY", saved.getId(), saved.getPatient(),
                Map.of("severity", saved.getSeverity().name(), "active", saved.getActive()));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PatientFlagResponse> getFlags(Long patientId, boolean includeInactive) {
        findPatient(patientId);
        return flagRepository.findByPatientIdOrderByIdAsc(patientId).stream()
                .filter(flag -> includeInactive || Boolean.TRUE.equals(flag.getActive()))
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public PatientFlagResponse addFlag(Long patientId, PatientFlagRequest request) {
        Patient patient = findPatient(patientId);
        rejectAllergyType(request);
        PatientFlag saved = flagRepository.save(PatientFlag.builder()
                .patient(patient)
                .type(request.type())
                .label(request.label().trim())
                .active(!Boolean.FALSE.equals(request.active()))
                .build());

        audit("ADD_PATIENT_FLAG", "PATIENT_FLAG", saved.getId(), patient,
                Map.of("type", saved.getType().name(), "active", saved.getActive()));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public PatientFlagResponse updateFlag(Long patientId, Long flagId, PatientFlagRequest request) {
        PatientFlag flag = flagRepository.findByIdAndPatientId(flagId, patientId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Patient tag not found"));
        if (flag.getAllergy() != null) {
            throw new HmsDomainException(CONFLICT, "Allergy tags are updated through the allergy record");
        }
        rejectAllergyType(request);
        flag.setType(request.type());
        flag.setLabel(request.label().trim());
        if (request.active() != null) {
            flag.setActive(request.active());
        }
        PatientFlag saved = flagRepository.save(flag);

        audit("UPDATE_PATIENT_FLAG", "PATIENT_FLAG", saved.getId(), saved.getPatient(),
                Map.of("type", saved.getType().name(), "active", saved.getActive()));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MedicalHistoryResponse> getMedicalHistory(Long patientId) {
        findPatient(patientId);
        return medicalHistoryRepository.findByPatientIdOrderByIdAsc(patientId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public MedicalHistoryResponse addMedicalHistory(Long patientId, MedicalHistoryRequest request) {
        Patient patient = findPatient(patientId);
        MedicalHistory saved = medicalHistoryRepository.save(MedicalHistory.builder()
                .patient(patient)
                .type(request.type())
                .condition(request.condition().trim())
                .since(TextValues.trimToNull(request.since()))
                .notes(TextValues.trimToNull(request.notes()))
                .recordedBy(currentUserService.requireUser())
                .build());

        audit("ADD_MEDICAL_HISTORY", "MEDICAL_HISTORY", saved.getId(), patient,
                Map.of("type", saved.getType().name()));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public MedicalHistoryResponse updateMedicalHistory(Long patientId, Long historyId, MedicalHistoryRequest request) {
        MedicalHistory history = medicalHistoryRepository.findByIdAndPatientId(historyId, patientId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Medical history entry not found"));
        history.setType(request.type());
        history.setCondition(request.condition().trim());
        history.setSince(TextValues.trimToNull(request.since()));
        history.setNotes(TextValues.trimToNull(request.notes()));
        MedicalHistory saved = medicalHistoryRepository.save(history);

        audit("UPDATE_MEDICAL_HISTORY", "MEDICAL_HISTORY", saved.getId(), saved.getPatient(),
                Map.of("type", saved.getType().name()));
        return toResponse(saved);
    }

    private Patient findPatient(Long patientId) {
        return patientRepository.findById(patientId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Patient not found"));
    }

    private void rejectAllergyType(PatientFlagRequest request) {
        if (request.type() == PatientFlagType.ALLERGY) {
            throw new HmsDomainException(BAD_REQUEST, "Record the allergy instead; its tag is added automatically");
        }
    }

    private String allergyLabel(PatientAllergy allergy) {
        return allergy.getAllergen() + " allergy";
    }

    private void audit(String action, String entityType, Long entityId, Patient patient, Map<String, Object> newValues) {
        auditService.log(AuditLogRequest.builder()
                .module("MEDICAL_RECORDS")
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .description(action + " for patient " + patient.getPatientNo())
                .newValues(newValues)
                .build());
    }

    private PatientAllergyResponse toResponse(PatientAllergy allergy) {
        return new PatientAllergyResponse(
                allergy.getId(),
                allergy.getPatient().getId(),
                allergy.getAllergen(),
                allergy.getReaction(),
                allergy.getSeverity(),
                Boolean.TRUE.equals(allergy.getActive())
        );
    }

    private PatientFlagResponse toResponse(PatientFlag flag) {
        return new PatientFlagResponse(
                flag.getId(),
                flag.getPatient().getId(),
                flag.getAllergy() == null ? null : flag.getAllergy().getId(),
                flag.getType(),
                flag.getLabel(),
                Boolean.TRUE.equals(flag.getActive())
        );
    }

    private MedicalHistoryResponse toResponse(MedicalHistory history) {
        return new MedicalHistoryResponse(
                history.getId(),
                history.getPatient().getId(),
                history.getType(),
                history.getCondition(),
                history.getSince(),
                history.getNotes(),
                history.getRecordedBy().getId(),
                PersonNames.of(history.getRecordedBy())
        );
    }
}
