package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.MedicationOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MedicationOrderRepository extends JpaRepository<MedicationOrder, Long> {

    List<MedicationOrder> findByAdmissionIdOrderByIdAsc(Long admissionId);

    @Query("select x.admission.id from MedicationOrder x where x.id = :id")
    Optional<Long> findAdmissionId(@Param("id") Long id);
}
