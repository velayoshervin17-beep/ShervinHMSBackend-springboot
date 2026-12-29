package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.AdmissionRequest;
import com.shervin_hms_project.hms.enums.AdmissionRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AdmissionRequestRepository extends JpaRepository<AdmissionRequest, Long>,
        JpaSpecificationExecutor<AdmissionRequest> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from AdmissionRequest r where r.id = :id")
    Optional<AdmissionRequest> findByIdForUpdate(@Param("id") Long id);

    Optional<AdmissionRequest> findByReservedBedId(Long bedId);

    List<AdmissionRequest> findByReservedBedIsNotNull();

    long countByStatusIn(Collection<AdmissionRequestStatus> statuses);

    boolean existsByPatientIdAndStatusIn(Long patientId, Collection<AdmissionRequestStatus> statuses);
}
