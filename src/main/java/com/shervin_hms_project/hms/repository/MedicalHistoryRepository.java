package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.MedicalHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MedicalHistoryRepository extends JpaRepository<MedicalHistory, Long> {

    List<MedicalHistory> findByPatientIdOrderByIdAsc(Long patientId);

    Optional<MedicalHistory> findByIdAndPatientId(Long id, Long patientId);
}
