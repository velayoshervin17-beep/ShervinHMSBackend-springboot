package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.PatientAlert;
import com.shervin_hms_project.hms.enums.PatientAlertStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PatientAlertRepository extends JpaRepository<PatientAlert, Long>,
        JpaSpecificationExecutor<PatientAlert> {

    List<PatientAlert> findByAdmissionIdOrderByReportedAtDescIdDesc(Long admissionId);

    long countByStatusNot(PatientAlertStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from PatientAlert a where a.id = :id")
    Optional<PatientAlert> findByIdForUpdate(@Param("id") Long id);
}
