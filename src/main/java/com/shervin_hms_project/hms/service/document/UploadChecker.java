package com.shervin_hms_project.hms.service.document;

import com.shervin_hms_project.hms.entity.Document;
import com.shervin_hms_project.hms.enums.DocumentGroup;
import com.shervin_hms_project.hms.enums.FileKind;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.storage.StorageProperties;
import com.shervin_hms_project.hms.storage.StorageService;
import com.shervin_hms_project.hms.storage.StoredObject;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/** The rules for a file: before the browser gets a link, and again on what really arrived. */
@Component
@RequiredArgsConstructor
public class UploadChecker {

    private final StorageProperties properties;
    private final StorageService storage;

    public FileKind requireAllowed(DocumentGroup group, String contentType, long size) {
        FileKind kind = FileKind.of(contentType).filter(found -> group.isFile() || found.isImage())
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, group.isFile()
                        ? "Only PDF, JPEG, PNG and WebP files are accepted"
                        : "Only JPEG, PNG and WebP pictures are accepted"));
        if (size <= 0) {
            throw new HmsDomainException(BAD_REQUEST, "The file is empty");
        }
        if (size > maxBytes(group)) {
            throw new HmsDomainException(BAD_REQUEST, tooLarge(group));
        }
        return kind;
    }

    /** What is wrong with the file in storage, or empty when it is what was announced. */
    public Optional<String> findProblem(Document document) {
        Optional<StoredObject> found = storage.find(document.getBucket(), document.getPath());
        if (found.isEmpty()) {
            return Optional.of("The file did not arrive. It was not saved.");
        }
        StoredObject stored = found.get();
        DocumentGroup group = document.getType().getGroup();
        if (stored.size() > maxBytes(group)) {
            return Optional.of(tooLarge(group));
        }
        if (stored.size() != document.getSizeBytes()) {
            return Optional.of("The file did not arrive complete. It was not saved.");
        }
        boolean sameType = document.getContentType().equalsIgnoreCase(stored.contentType())
                && FileKind.of(document.getContentType()).filter(kind -> kind.matches(stored.start())).isPresent();
        return sameType ? Optional.empty()
                : Optional.of("The file is damaged or is not the type its name says. It was not saved.");
    }

    private long maxBytes(DocumentGroup group) {
        return group.isPhoto() ? properties.maxPhotoBytes() : properties.maxDocumentBytes();
    }

    private String tooLarge(DocumentGroup group) {
        return "The %s is too large. The limit is %d MB.".formatted(
                group.isPhoto() ? "photo" : group.isFile() ? "file" : "picture", maxBytes(group) / (1024 * 1024));
    }
}
