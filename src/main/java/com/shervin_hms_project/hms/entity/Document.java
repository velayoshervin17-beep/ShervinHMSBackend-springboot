package com.shervin_hms_project.hms.entity;

import com.shervin_hms_project.hms.entity.base.Auditable;
import com.shervin_hms_project.hms.enums.DocumentStatus;
import com.shervin_hms_project.hms.enums.DocumentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** A photo, ID picture or document of one patient or one employee. The file itself is in the storage service. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "documents")
public class Document extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "patient_id", updatable = false)
    private Long patientId;

    @Column(name = "employee_id", updatable = false)
    private Long employeeId;

    @Column(name = "admission_id")
    private Long admissionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 40)
    private DocumentType type;

    @Column(name = "bucket", nullable = false, updatable = false, length = 100)
    private String bucket;

    @Column(name = "path", nullable = false, updatable = false, unique = true, length = 200)
    private String path;

    @Column(name = "original_file_name", nullable = false, length = 255)
    private String originalFileName;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private Long sizeBytes;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DocumentStatus status = DocumentStatus.PENDING_UPLOAD;

    /** The files that were chosen together. */
    @Column(name = "upload_batch_id", nullable = false, updatable = false)
    private UUID uploadBatchId;

    @Column(name = "object_removed_at")
    private LocalDateTime objectRemovedAt;
}
