package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.PatientFlag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PatientFlagRepository extends JpaRepository<PatientFlag, Long> {

    List<PatientFlag> findByPatientIdOrderByIdAsc(Long patientId);

    Optional<PatientFlag> findByIdAndPatientId(Long id, Long patientId);

    Optional<PatientFlag> findByAllergyId(Long allergyId);
}
