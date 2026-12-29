package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.PatientIdentification;
import com.shervin_hms_project.hms.enums.PatientIdType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PatientIdentificationRepository extends JpaRepository<PatientIdentification, Long> {

    List<PatientIdentification> findByPatientIdOrderBySlot(Long patientId);

    Optional<PatientIdentification> findByPatientIdAndSlot(Long patientId, short slot);

    @EntityGraph(attributePaths = {"patient"})
    List<PatientIdentification> findByTypeAndNumberOrderByPatientId(PatientIdType type, String number);
}
