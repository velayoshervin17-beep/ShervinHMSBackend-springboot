package com.shervin_hms_project.hms.controller.document;

import com.shervin_hms_project.hms.dto.document.ChangeDocumentTypeRequest;
import com.shervin_hms_project.hms.dto.document.DocumentLinkResponse;
import com.shervin_hms_project.hms.dto.document.DocumentResponse;
import com.shervin_hms_project.hms.dto.document.OpenDocumentRequest;
import com.shervin_hms_project.hms.dto.document.OwnerRequest;
import com.shervin_hms_project.hms.dto.document.UploadLinksResponse;
import com.shervin_hms_project.hms.dto.document.UploadRequest;
import com.shervin_hms_project.hms.dto.document.UploadResultResponse;
import com.shervin_hms_project.hms.service.document.DocumentOwner;
import com.shervin_hms_project.hms.service.document.DocumentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Photos and documents of patients and employees. The permission depends on the type of file, so DocumentAccess checks it.
 * Every call names the patient or employee, and a file of someone else is "not found".
 */
@RestController
@RequestMapping("/api/documents")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    @PostMapping("/uploads")
    public ResponseEntity<UploadLinksResponse> requestUpload(@Valid @RequestBody UploadRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(documentService.requestUpload(request));
    }

    @PostMapping("/uploads/{batchId}/complete")
    public UploadResultResponse complete(@PathVariable UUID batchId, @RequestBody OwnerRequest owner) {
        return documentService.complete(batchId, new DocumentOwner(owner.patientId(), owner.employeeId()));
    }

    @GetMapping
    public List<DocumentResponse> list(
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) Long employeeId) {
        return documentService.list(new DocumentOwner(patientId, employeeId));
    }

    @GetMapping("/patient-photo")
    public DocumentLinkResponse getPatientPhoto(@RequestParam Long patientId) {
        return documentService.getPatientPhoto(patientId);
    }

    @GetMapping("/{documentId}")
    public DocumentResponse get(
            @PathVariable UUID documentId,
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) Long employeeId) {
        return documentService.get(documentId, new DocumentOwner(patientId, employeeId));
    }

    /** A POST, because opening a file is written to the audit log. */
    @PostMapping("/{documentId}/link")
    public DocumentLinkResponse createLink(@PathVariable UUID documentId, @RequestBody OpenDocumentRequest request) {
        return documentService.createDownloadLink(documentId,
                new DocumentOwner(request.patientId(), request.employeeId()), Boolean.TRUE.equals(request.download()));
    }

    @PatchMapping("/{documentId}")
    public DocumentResponse changeType(@PathVariable UUID documentId, @Valid @RequestBody ChangeDocumentTypeRequest request) {
        return documentService.changeType(documentId,
                new DocumentOwner(request.patientId(), request.employeeId()), request.type());
    }

    @DeleteMapping("/{documentId}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID documentId,
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) Long employeeId) {
        documentService.delete(documentId, new DocumentOwner(patientId, employeeId));
        return ResponseEntity.noContent().build();
    }
}
