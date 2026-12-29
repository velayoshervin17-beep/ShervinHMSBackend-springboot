package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.Discharge;
import com.shervin_hms_project.hms.enums.DischargeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public interface DischargeRepository extends JpaRepository<Discharge, Long> {

    Optional<Discharge> findByAdmissionId(Long admissionId);

    @Query("select d.admission.id from Discharge d where d.admission.id in :admissionIds and d.status = :status")
    Set<Long> findAdmissionIdsByStatus(@Param("admissionIds") Collection<Long> admissionIds, @Param("status") DischargeStatus status);
}
