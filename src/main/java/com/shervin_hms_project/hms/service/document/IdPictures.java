package com.shervin_hms_project.hms.service.document;

import com.shervin_hms_project.hms.entity.Document;
import com.shervin_hms_project.hms.enums.DocumentStatus;
import com.shervin_hms_project.hms.enums.DocumentType;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.DocumentRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;

/** Pictures of patients' IDs. A picture becomes final only together with its ID; one that is left over is cleaned up. */
@Component
@RequiredArgsConstructor
public class IdPictures {

    private static final String GONE = "The picture is no longer there. Choose it again.";

    private final DocumentRepository documentRepository;
    private final CurrentUserService currentUserService;
    private final UploadChecker checker;

    /** Checks a new picture in storage. Call this outside a transaction. */
    public void requireArrived(Long patientId, UUID documentId) {
        Document picture = documentRepository.findById(documentId)
                .filter(document -> document.getType() == DocumentType.PATIENT_ID && DocumentOwner.patient(patientId).owns(document))
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, GONE));
        if (picture.getStatus() == DocumentStatus.PENDING_UPLOAD) {
            if (!currentUserService.requireUser().getId().equals(picture.getCreatedBy())) {
                throw new HmsDomainException(BAD_REQUEST, GONE);
            }
            checker.findProblem(picture).ifPresent(problem -> {
                throw new HmsDomainException(BAD_REQUEST, problem);
            });
        }
    }

    /** Only a new picture can be kept, so one picture cannot belong to two IDs. */
    public void keep(UUID documentId) {
        Document picture = documentRepository.findByIdForUpdate(documentId)
                .filter(document -> document.getStatus() == DocumentStatus.PENDING_UPLOAD)
                .orElseThrow(() -> new HmsDomainException(CONFLICT, GONE));
        picture.setStatus(DocumentStatus.ACTIVE);
    }

    public void remove(UUID documentId) {
        documentRepository.findByIdForUpdate(documentId).ifPresent(picture -> picture.setStatus(DocumentStatus.DELETED));
    }
}
