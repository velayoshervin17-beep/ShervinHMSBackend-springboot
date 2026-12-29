package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.TreatmentPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TreatmentPlanRepository extends JpaRepository<TreatmentPlan, Long> {

    List<TreatmentPlan> findByAdmissionIdOrderByVersionDesc(Long admissionId);

    Optional<TreatmentPlan> findFirstByAdmissionIdOrderByVersionDesc(Long admissionId);
}
