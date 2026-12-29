package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.OutpatientPrescription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OutpatientPrescriptionRepository extends JpaRepository<OutpatientPrescription, Long> {

    List<OutpatientPrescription> findByVisitIdOrderByPrescribedAtDescIdDesc(Long visitId);

    List<OutpatientPrescription> findByPatientIdOrderByPrescribedAtDescIdDesc(Long patientId);
}
