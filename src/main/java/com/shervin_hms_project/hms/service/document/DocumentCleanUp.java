package com.shervin_hms_project.hms.service.document;

import com.shervin_hms_project.hms.entity.Document;
import com.shervin_hms_project.hms.enums.DocumentStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.DocumentRepository;
import com.shervin_hms_project.hms.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/** Ends uploads that were never finished and takes their files out of storage, once their link has stopped working. */
@Component
@RequiredArgsConstructor
public class DocumentCleanUp {

    private static final Logger log = LoggerFactory.getLogger(DocumentCleanUp.class);
    private static final Duration WAIT = StorageService.UPLOAD_LINK_LIFE.plusMinutes(10);
    private static final Limit AT_ONCE = Limit.of(100);

    private final DocumentRepository documentRepository;
    private final StorageService storage;
    private final TransactionTemplate transaction;

    @Scheduled(initialDelayString = "${app.storage.clean-up-minutes}", fixedDelayString = "${app.storage.clean-up-minutes}",
            timeUnit = TimeUnit.MINUTES)
    public void run() {
        if (!storage.isReady()) {
            return;
        }
        // Marked first, so an upload that is completed at this moment is not saved without its file.
        List<Document> old = transaction.execute(status -> {
            List<Document> found = documentRepository.findToCleanUp(LocalDateTime.now().minus(WAIT), AT_ONCE);
            found.stream().filter(document -> document.getStatus() == DocumentStatus.PENDING_UPLOAD)
                    .forEach(document -> document.setStatus(DocumentStatus.FAILED));
            return found;
        });
        Map<String, List<Document>> byBucket = old.stream().collect(Collectors.groupingBy(Document::getBucket));
        byBucket.forEach((bucket, documents) -> {
            try {
                storage.delete(bucket, documents.stream().map(Document::getPath).toList());
            } catch (HmsDomainException e) {
                log.warn("{} files stay in storage until the next clean-up", documents.size());
                return;
            }
            transaction.executeWithoutResult(status -> documentRepository
                    .findAllById(documents.stream().map(Document::getId).toList())
                    .forEach(document -> document.setObjectRemovedAt(LocalDateTime.now())));
        });
    }
}
