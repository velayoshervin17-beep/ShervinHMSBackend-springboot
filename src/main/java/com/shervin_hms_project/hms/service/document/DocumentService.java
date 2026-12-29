package com.shervin_hms_project.hms.service.document;

import com.shervin_hms_project.hms.dto.document.DocumentLinkResponse;
import com.shervin_hms_project.hms.dto.document.DocumentResponse;
import com.shervin_hms_project.hms.dto.document.UploadLinksResponse;
import com.shervin_hms_project.hms.dto.document.UploadRequest;
import com.shervin_hms_project.hms.dto.document.UploadRequest.FileToUpload;
import com.shervin_hms_project.hms.dto.document.UploadResultResponse;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.Document;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.DocumentGroup;
import com.shervin_hms_project.hms.enums.DocumentStatus;
import com.shervin_hms_project.hms.enums.DocumentType;
import com.shervin_hms_project.hms.enums.FileKind;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.AdmissionRepository;
import com.shervin_hms_project.hms.repository.DocumentRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.storage.StorageProperties;
import com.shervin_hms_project.hms.storage.StorageService;
import com.shervin_hms_project.hms.storage.UploadLink;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/**
 * Photos and documents. An upload has three steps: ask for links, send the files straight to storage, then complete.
 * Storage is never called while a database transaction is open, so a slow answer does not hold a connection.
 */
@Service
@RequiredArgsConstructor
public class DocumentService {

    private static final int MAX_FILES = 10;

    private final DocumentRepository documentRepository;
    private final AdmissionRepository admissionRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final DocumentAccess access;
    private final DocumentAudit audit;
    private final UploadChecker checker;
    private final StorageService storage;
    private final StorageProperties properties;
    private final TransactionTemplate transaction;

    public UploadLinksResponse requestUpload(UploadRequest request) {
        DocumentOwner owner = new DocumentOwner(request.patientId(), request.employeeId());
        DocumentGroup group = groupOf(request.files(), owner);
        access.requireWrite(group, owner);
        audit.describe(owner); // The patient or employee must exist.
        requireAdmissionOfPatient(request.admissionId(), group, owner);

        UUID batchId = UUID.randomUUID();
        String bucket = group == DocumentGroup.EMPLOYEE_PHOTO ? properties.avatarBucket() : properties.documentBucket();
        List<Document> documents = new ArrayList<>();
        for (FileToUpload file : request.files()) {
            FileKind kind = checker.requireAllowed(group, file.contentType(), file.size());
            documents.add(Document.builder()
                    .patientId(owner.patientId())
                    .employeeId(owner.employeeId())
                    .admissionId(request.admissionId())
                    .type(file.type())
                    .bucket(bucket)
                    .path(folder(group) + "/" + UUID.randomUUID() + kind.getExtension())
                    .originalFileName(cleanName(file.fileName()))
                    .contentType(kind.getContentType())
                    .sizeBytes(file.size())
                    .uploadBatchId(batchId)
                    .build());
        }
        Instant expiresAt = Instant.now().plus(StorageService.UPLOAD_LINK_LIFE);
        List<UploadLink> links = forEachFile(documents,
                document -> storage.createUploadLink(bucket, document.getPath(), document.getContentType()));
        List<Document> saved = documentRepository.saveAllAndFlush(documents);

        List<UploadLinksResponse.FileLink> files = new ArrayList<>();
        for (int i = 0; i < links.size(); i++) {
            UploadLink link = links.get(i);
            files.add(new UploadLinksResponse.FileLink(saved.get(i).getId(), link.url(), link.method(), link.headers()));
        }
        return new UploadLinksResponse(batchId, expiresAt, files);
    }

    /** Checks what arrived and saves it. Asking again gives the same answer and writes no second audit entry. */
    public UploadResultResponse complete(UUID batchId, DocumentOwner owner) {
        Long userId = currentUserService.requireUser().getId();
        List<Document> batch = documentRepository.findByUploadBatchId(batchId).stream()
                .filter(document -> owner.owns(document) && userId.equals(document.getCreatedBy()))
                .toList();
        if (batch.isEmpty()) {
            throw new HmsDomainException(NOT_FOUND, "Upload not found");
        }
        DocumentGroup group = batch.getFirst().getType().getGroup();
        access.requireWrite(group, owner);
        if (group == DocumentGroup.PATIENT_ID) {
            throw new HmsDomainException(CONFLICT, "A picture of an ID is saved together with the ID");
        }

        List<Document> pending = batch.stream().filter(DocumentService::isPending).toList();
        List<Optional<String>> found = forEachFile(pending, checker::findProblem);
        Map<UUID, Optional<String>> problems = new HashMap<>();
        for (int i = 0; i < pending.size(); i++) {
            problems.put(pending.get(i).getId(), found.get(i));
        }
        return transaction.execute(status -> finish(batchId, owner, group, problems));
    }

    private UploadResultResponse finish(UUID batchId, DocumentOwner owner, DocumentGroup group, Map<UUID, Optional<String>> problems) {
        List<Document> batch = documentRepository.findBatchForUpdate(batchId);
        boolean firstTime = false;
        for (Document document : batch) {
            if (isPending(document) && problems.containsKey(document.getId())) {
                firstTime = true;
                if (problems.get(document.getId()).isPresent()) {
                    document.setStatus(DocumentStatus.FAILED);
                } else {
                    activate(document, owner);
                }
            }
        }
        int saved = (int) batch.stream().filter(document -> document.getStatus() != DocumentStatus.FAILED).count();
        if (firstTime) {
            documentRepository.flush();
            auditUpload(owner, group, saved, batch.size());
        }
        return new UploadResultResponse(saved, batch.size(), batch.stream().map(document -> {
            boolean isSaved = document.getStatus() != DocumentStatus.FAILED;
            return new UploadResultResponse.FileResult(document.getId(), isSaved, isSaved ? null
                    : problems.getOrDefault(document.getId(), Optional.empty()).orElse("This file was not saved."));
        }).toList());
    }

    private void activate(Document document, DocumentOwner owner) {
        if (document.getType().getGroup().isPhoto()) {
            findActive(owner, document.getType().getGroup()).forEach(old -> old.setStatus(DocumentStatus.DELETED));
            documentRepository.flush(); // The old photo must be gone first: only one may be active.
        }
        document.setStatus(DocumentStatus.ACTIVE);
    }

    private void auditUpload(DocumentOwner owner, DocumentGroup group, int saved, int total) {
        if (group.isPhoto()) {
            if (saved == 1) {
                audit.log(owner, "UPDATE_PHOTO", "Updated the profile photo of");
            } else {
                audit.logFailed(owner, "UPDATE_PHOTO", "Could not update the profile photo of");
            }
            return;
        }
        String files = total == 1 ? " file" : " files";
        if (saved == total) {
            audit.log(owner, "UPLOAD_FILES", "Uploaded " + total + files + " to");
        } else if (saved > 0) {
            audit.log(owner, "UPLOAD_FILES", "Uploaded " + saved + " of " + total + files + " to");
        } else {
            audit.logFailed(owner, "UPLOAD_FILES", "Uploaded 0 of " + total + files + " to");
        }
    }

    /** Opens or downloads a file. Everything except a profile photo is written to the audit log. */
    public DocumentLinkResponse createDownloadLink(UUID documentId, DocumentOwner owner, boolean download) {
        Document document = findActive(documentId, owner);
        DocumentGroup group = document.getType().getGroup();
        access.requireRead(group);
        DocumentLinkResponse link = link(document, download);
        if (group == DocumentGroup.PATIENT_ID) {
            audit.logId(owner.patientId(), "OPEN_ID", "Opened an ID of");
        } else if (group.isFile()) {
            audit.log(owner, download ? "DOWNLOAD_FILE" : "OPEN_FILE", (download ? "Downloaded" : "Opened") + " a file of");
        }
        return link;
    }

    /** A temporary link to the patient's photo. Without a photo, or without storage, the app shows initials. */
    public DocumentLinkResponse getPatientPhoto(Long patientId) {
        access.requireRead(DocumentGroup.PATIENT_PHOTO);
        List<Document> photo = findActive(DocumentOwner.patient(patientId), DocumentGroup.PATIENT_PHOTO);
        return photo.isEmpty() || !storage.isReady() ? new DocumentLinkResponse(null, null) : link(photo.getFirst(), false);
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> list(DocumentOwner owner) {
        DocumentGroup group = owner.isPatient() ? DocumentGroup.MEDICAL_FILE : DocumentGroup.EMPLOYEE_FILE;
        access.requireRead(group);
        audit.describe(owner); // The patient or employee must exist.
        return toResponses(findActive(owner, group));
    }

    @Transactional(readOnly = true)
    public DocumentResponse get(UUID documentId, DocumentOwner owner) {
        Document document = findActive(documentId, owner);
        access.requireRead(document.getType().getGroup());
        return toResponses(List.of(document)).getFirst();
    }

    @Transactional
    public DocumentResponse changeType(UUID documentId, DocumentOwner owner, DocumentType type) {
        Document document = findActive(documentId, owner);
        DocumentGroup group = document.getType().getGroup();
        access.requireWrite(group, owner);
        if (!group.isFile() || type.getGroup() != group) {
            throw new HmsDomainException(BAD_REQUEST, "This type cannot be used for this file");
        }
        if (document.getType() != type) {
            document.setType(type);
            audit.log(owner, "CHANGE_FILE_TYPE", "Changed the type of a file of");
        }
        return toResponses(List.of(document)).getFirst();
    }

    /** The row and the file are kept, but nobody can list or open it any more. */
    @Transactional
    public void delete(UUID documentId, DocumentOwner owner) {
        Document document = findActive(documentId, owner);
        DocumentGroup group = document.getType().getGroup();
        access.requireWrite(group, owner);
        if (group == DocumentGroup.PATIENT_ID) {
            throw new HmsDomainException(CONFLICT, "Remove the ID instead");
        }
        document.setStatus(DocumentStatus.DELETED);
        if (group.isPhoto()) {
            audit.log(owner, "REMOVE_PHOTO", "Removed the profile photo of");
        } else {
            audit.log(owner, "DELETE_FILE", "Deleted a file of");
        }
    }

    private Document findActive(UUID documentId, DocumentOwner owner) {
        return documentRepository.findById(documentId)
                .filter(document -> document.getStatus() == DocumentStatus.ACTIVE && owner.owns(document))
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Document not found"));
    }

    private List<Document> findActive(DocumentOwner owner, DocumentGroup group) {
        List<DocumentType> types = Arrays.stream(DocumentType.values()).filter(type -> type.getGroup() == group).toList();
        return documentRepository.findOfOwner(owner.patientId(), owner.employeeId(), DocumentStatus.ACTIVE, types);
    }

    private DocumentLinkResponse link(Document document, boolean download) {
        Duration life = Duration.ofMinutes(properties.downloadLinkMinutes());
        Instant expiresAt = Instant.now().plus(life);
        return new DocumentLinkResponse(storage.createDownloadLink(document.getBucket(), document.getPath(), life,
                download ? document.getOriginalFileName() : null), expiresAt);
    }

    private static DocumentGroup groupOf(List<FileToUpload> files, DocumentOwner owner) {
        if (files.size() > MAX_FILES) {
            throw new HmsDomainException(BAD_REQUEST, "You can upload up to " + MAX_FILES + " files at a time");
        }
        Set<DocumentGroup> groups = files.stream().map(file -> file.type().getGroup()).collect(Collectors.toSet());
        DocumentGroup group = groups.iterator().next();
        if (groups.size() > 1 || group.isForPatient() != owner.isPatient()) {
            throw new HmsDomainException(BAD_REQUEST, "These file types cannot be uploaded together or to this person");
        }
        if (!group.isFile() && files.size() > 1) {
            throw new HmsDomainException(BAD_REQUEST, "Choose one picture");
        }
        return group;
    }

    private void requireAdmissionOfPatient(Long admissionId, DocumentGroup group, DocumentOwner owner) {
        if (admissionId == null) {
            return;
        }
        boolean belongs = group == DocumentGroup.MEDICAL_FILE
                && admissionRepository.findByPatientId(owner.patientId()).stream().anyMatch(stay -> stay.getId().equals(admissionId));
        if (!belongs) {
            throw new HmsDomainException(BAD_REQUEST, "Admission not found for this patient");
        }
    }

    private static String folder(DocumentGroup group) {
        return switch (group) {
            case PATIENT_PHOTO -> "patient-photos";
            case PATIENT_ID -> "patient-ids";
            case MEDICAL_FILE -> "patient-documents";
            case EMPLOYEE_PHOTO -> "employees";
            case EMPLOYEE_FILE -> "employee-documents";
        };
    }

    /** The name is only shown and used for downloads. The path in storage never contains it. */
    private static String cleanName(String fileName) {
        String name = fileName.replaceAll("\\p{Cntrl}", "").replaceAll("^.*[/\\\\]", "").trim();
        return name.isEmpty() ? "file" : name.substring(0, Math.min(name.length(), 255));
    }

    /** Asks storage about all files of an upload at the same time. The answers are in the order of the files. */
    private static <T> List<T> forEachFile(List<Document> documents, Function<Document, T> work) {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<CompletableFuture<T>> answers = documents.stream()
                    .map(document -> CompletableFuture.supplyAsync(() -> work.apply(document), executor)).toList();
            return answers.stream().map(CompletableFuture::join).toList();
        } catch (CompletionException e) {
            throw e.getCause() instanceof RuntimeException cause ? cause : e;
        }
    }

    private static boolean isPending(Document document) {
        return document.getStatus() == DocumentStatus.PENDING_UPLOAD;
    }

    private List<DocumentResponse> toResponses(List<Document> documents) {
        Map<Long, String> admissions = admissionRepository.findAllById(ids(documents, Document::getAdmissionId)).stream()
                .collect(Collectors.toMap(Admission::getId, Admission::getAdmissionNo));
        Map<Long, String> users = userRepository.findAllById(ids(documents, Document::getCreatedBy)).stream()
                .collect(Collectors.toMap(User::getId, PersonNames::of));
        return documents.stream().map(document -> new DocumentResponse(
                document.getId(),
                document.getType(),
                document.getOriginalFileName(),
                document.getContentType(),
                document.getSizeBytes(),
                document.getAdmissionId(),
                document.getAdmissionId() == null ? null : admissions.get(document.getAdmissionId()),
                document.getCreatedAt(),
                document.getCreatedBy() == null ? null : users.get(document.getCreatedBy()))).toList();
    }

    private static Set<Long> ids(List<Document> documents, Function<Document, Long> id) {
        return documents.stream().map(id).filter(Objects::nonNull).collect(Collectors.toSet());
    }
}
