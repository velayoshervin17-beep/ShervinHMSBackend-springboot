package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.PatientAllergy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PatientAllergyRepository extends JpaRepository<PatientAllergy, Long> {

    List<PatientAllergy> findByPatientIdOrderByIdAsc(Long patientId);

    List<PatientAllergy> findByPatientIdInAndActiveTrueOrderByIdAsc(Collection<Long> patientIds);

    Optional<PatientAllergy> findByIdAndPatientId(Long id, Long patientId);
}
