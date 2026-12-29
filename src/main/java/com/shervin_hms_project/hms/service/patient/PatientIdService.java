package com.shervin_hms_project.hms.service.patient;

import com.shervin_hms_project.hms.dto.patient.CheckPatientIdRequest;
import com.shervin_hms_project.hms.dto.patient.PatientIdNumberResponse;
import com.shervin_hms_project.hms.dto.patient.PatientIdTypeResponse;
import com.shervin_hms_project.hms.dto.patient.PatientIdsResponse;
import com.shervin_hms_project.hms.dto.patient.SameIdPatientResponse;
import com.shervin_hms_project.hms.dto.patient.SavePatientIdRequest;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.entity.PatientIdentification;
import com.shervin_hms_project.hms.enums.PatientIdType;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.PatientIdentificationRepository;
import com.shervin_hms_project.hms.repository.PatientRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.service.document.DocumentAudit;
import com.shervin_hms_project.hms.service.document.IdPictures;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.TextValues;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/** The IDs of a patient. They are never needed to register or admit someone. */
@Service
@RequiredArgsConstructor
public class PatientIdService {

    private final PatientIdentificationRepository identificationRepository;
    private final PatientRepository patientRepository;
    private final CurrentUserService currentUserService;
    private final IdPictures pictures;
    private final DocumentAudit audit;
    private final TransactionTemplate transaction;

    public List<PatientIdTypeResponse> getTypes() {
        return Arrays.stream(PatientIdType.values()).map(type -> new PatientIdTypeResponse(type, type.getLabel(),
                type.isPrimary(), type.getMaxLength(), type.getPattern(), type.getRule(), type.getHint())).toList();
    }

    @Transactional(readOnly = true)
    public PatientIdsResponse get(Long patientId) {
        if (!patientRepository.existsById(patientId)) {
            throw new HmsDomainException(NOT_FOUND, "Patient not found");
        }
        return toResponse(identificationRepository.findByPatientIdOrderBySlot(patientId));
    }

    /** Adds the ID in this place, or changes the one that is there. */
    public PatientIdsResponse save(Long patientId, int slot, SavePatientIdRequest request) {
        requireSlot(slot);
        String number = TextValues.trimToNull(request.number()) == null ? null : requireValid(request.type(), request.number());
        if (request.documentId() != null) {
            pictures.requireArrived(patientId, request.documentId());
        }
        return transaction.execute(status -> save(patientId, (short) slot, request, number));
    }

    private PatientIdsResponse save(Long patientId, short slot, SavePatientIdRequest request, String number) {
        // Locked, so two people cannot fill the same place at the same time.
        Patient patient = patientRepository.findByIdForUpdate(patientId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Patient not found"));
        PatientIdentification saved = identificationRepository.findByPatientIdAndSlot(patientId, slot).orElse(null);
        boolean isNew = saved == null;
        if (number == null && (isNew || saved.getType() != request.type())) {
            throw new HmsDomainException(BAD_REQUEST, "Enter the ID number");
        }
        PatientIdentification id = isNew ? PatientIdentification.builder().patient(patient).slot(slot).build() : saved;
        id.setType(request.type());
        if (number != null) {
            id.setNumber(number);
        }
        if (!Objects.equals(id.getDocumentId(), request.documentId())) {
            changePicture(id, request);
        }
        identificationRepository.saveAndFlush(id);
        audit.logId(patientId, isNew ? "ADD_ID" : "UPDATE_ID", isNew ? "Added an ID to" : "Updated an ID of");
        return toResponse(identificationRepository.findByPatientIdOrderBySlot(patientId));
    }

    private void changePicture(PatientIdentification id, SavePatientIdRequest request) {
        UUID old = id.getDocumentId();
        if (request.documentId() != null) {
            if (!Boolean.TRUE.equals(request.agreed())) {
                throw new HmsDomainException(BAD_REQUEST, "The patient must agree before a picture of the ID is kept");
            }
            pictures.keep(request.documentId());
        }
        if (old != null) {
            pictures.remove(old);
        }
        id.setDocumentId(request.documentId());
        id.setConsentedAt(request.documentId() == null ? null : LocalDateTime.now());
        id.setConsentRecordedBy(request.documentId() == null ? null : currentUserService.requireUser());
    }

    @Transactional
    public PatientIdsResponse remove(Long patientId, int slot) {
        PatientIdentification id = find(patientId, slot);
        identificationRepository.delete(id);
        identificationRepository.flush();
        if (id.getDocumentId() != null) {
            pictures.remove(id.getDocumentId());
        }
        audit.logId(patientId, "REMOVE_ID", "Removed an ID of");
        return toResponse(identificationRepository.findByPatientIdOrderBySlot(patientId));
    }

    @Transactional
    public PatientIdNumberResponse showNumber(Long patientId, int slot) {
        PatientIdentification id = find(patientId, slot);
        audit.logId(patientId, "SHOW_ID_NUMBER", "Showed the full number of an ID of");
        return new PatientIdNumberResponse(id.getNumber());
    }

    /** Other patients with this ID. Only a warning: the ID can still be saved. */
    @Transactional(readOnly = true)
    public List<SameIdPatientResponse> findSame(CheckPatientIdRequest request) {
        String number = requireValid(request.type(), request.number());
        return identificationRepository.findByTypeAndNumberOrderByPatientId(request.type(), number).stream()
                .map(PatientIdentification::getPatient)
                .filter(patient -> !patient.getId().equals(request.patientId()))
                .distinct()
                .map(patient -> new SameIdPatientResponse(patient.getId(), patient.getPatientNo(), PersonNames.of(patient), patient.getDateOfBirth()))
                .toList();
    }

    private PatientIdentification find(Long patientId, int slot) {
        requireSlot(slot);
        return identificationRepository.findByPatientIdAndSlot(patientId, (short) slot)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "ID not found"));
    }

    private static void requireSlot(int slot) {
        if (slot < 1 || slot > 3) {
            throw new HmsDomainException(BAD_REQUEST, "A patient has one main ID and up to two optional IDs");
        }
    }

    private static String requireValid(PatientIdType type, String number) {
        String normalized = PatientIdType.normalize(number);
        if (type == PatientIdType.NATIONAL_ID && normalized.matches("\\d{12}")) {
            throw new HmsDomainException(BAD_REQUEST, "This looks like the 12-digit PhilSys Number. Enter the 16-digit card number instead.");
        }
        if (!type.accepts(normalized)) {
            throw new HmsDomainException(BAD_REQUEST, "Check the number. " + type.getLabel() + " has " + type.getRule() + ".");
        }
        return normalized;
    }

    private static PatientIdsResponse toResponse(List<PatientIdentification> ids) {
        return new PatientIdsResponse(ids.stream().anyMatch(id -> id.getSlot() == PatientIdentification.MAIN_SLOT),
                ids.stream().map(id -> new PatientIdsResponse.PatientIdResponse(
                        id.getSlot(),
                        id.getType(),
                        id.getType().getLabel(),
                        id.getType().isPrimary(),
                        mask(id.getNumber()),
                        id.getDocumentId(),
                        id.getConsentedAt(),
                        PersonNames.of(id.getConsentRecordedBy()))).toList());
    }

    private static String mask(String number) {
        return "••••" + (number.length() > 4 ? " " + number.substring(number.length() - 4) : "");
    }
}
