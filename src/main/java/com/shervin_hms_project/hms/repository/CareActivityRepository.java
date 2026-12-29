package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.CareActivity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CareActivityRepository extends JpaRepository<CareActivity, Long> {

    List<CareActivity> findByAdmissionIdOrderByPerformedAtDescIdDesc(Long admissionId);
}
