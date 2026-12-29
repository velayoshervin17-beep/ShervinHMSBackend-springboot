package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.Document;
import com.shervin_hms_project.hms.enums.DocumentStatus;
import com.shervin_hms_project.hms.enums.DocumentType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<Document, UUID> {

    List<Document> findByUploadBatchId(UUID uploadBatchId);

    /** Locks the rows, so the same upload cannot be finished twice at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Document d where d.uploadBatchId = :batchId order by d.id")
    List<Document> findBatchForUpdate(@Param("batchId") UUID batchId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Document d where d.id = :id")
    Optional<Document> findByIdForUpdate(@Param("id") UUID id);

    /** Pass only one owner. The other one is null, which matches no row. */
    @Query("""
            select d from Document d
            where (d.patientId = :patientId or d.employeeId = :employeeId) and d.status = :status and d.type in :types
            order by d.createdAt desc, d.id
            """)
    List<Document> findOfOwner(
            @Param("patientId") Long patientId,
            @Param("employeeId") Long employeeId,
            @Param("status") DocumentStatus status,
            @Param("types") Collection<DocumentType> types);

    List<Document> findByEmployeeIdInAndTypeAndStatus(Collection<Long> employeeIds, DocumentType type, DocumentStatus status);

    /**
     * Files to take out of storage: uploads that were not finished in time or were refused, and replaced photos of
     * employees, which anyone with the old address could still open.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select d from Document d
            where d.objectRemovedAt is null
              and ((d.status in (com.shervin_hms_project.hms.enums.DocumentStatus.PENDING_UPLOAD,
                                 com.shervin_hms_project.hms.enums.DocumentStatus.FAILED) and d.createdAt < :before)
                or (d.status = com.shervin_hms_project.hms.enums.DocumentStatus.DELETED
                    and d.type = com.shervin_hms_project.hms.enums.DocumentType.EMPLOYEE_PHOTO))
            order by d.createdAt
            """)
    List<Document> findToCleanUp(@Param("before") LocalDateTime before, Limit limit);
}
