package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.NursingCarePlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NursingCarePlanRepository extends JpaRepository<NursingCarePlan, Long> {

    List<NursingCarePlan> findByAdmissionIdOrderByIdAsc(Long admissionId);
}
