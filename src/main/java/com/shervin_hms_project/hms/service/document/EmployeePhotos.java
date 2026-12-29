package com.shervin_hms_project.hms.service.document;

import com.shervin_hms_project.hms.entity.Document;
import com.shervin_hms_project.hms.enums.DocumentStatus;
import com.shervin_hms_project.hms.enums.DocumentType;
import com.shervin_hms_project.hms.repository.DocumentRepository;
import com.shervin_hms_project.hms.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The addresses of employees' photos. These are public, so they can be shown in every list. */
@Component
@RequiredArgsConstructor
public class EmployeePhotos {

    private final DocumentRepository documentRepository;
    private final StorageService storage;

    /** By employee ID. An employee without a photo is not in the answer. */
    public Map<Long, String> urls(Collection<Long> employeeIds) {
        if (employeeIds.isEmpty() || !storage.isReady()) {
            return Collections.emptyMap();
        }
        return documentRepository.findByEmployeeIdInAndTypeAndStatus(employeeIds, DocumentType.EMPLOYEE_PHOTO, DocumentStatus.ACTIVE)
                .stream().collect(Collectors.toMap(Document::getEmployeeId,
                        photo -> storage.publicUrl(photo.getBucket(), photo.getPath())));
    }

    public String url(Long employeeId) {
        return employeeId == null ? null : urls(List.of(employeeId)).get(employeeId);
    }
}
