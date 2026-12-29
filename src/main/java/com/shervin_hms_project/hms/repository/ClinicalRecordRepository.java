package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.ClinicalRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClinicalRecordRepository extends JpaRepository<ClinicalRecord, Long> {

    List<ClinicalRecord> findByPatientIdOrderByRecordedAtDescIdDesc(Long patientId);
}
