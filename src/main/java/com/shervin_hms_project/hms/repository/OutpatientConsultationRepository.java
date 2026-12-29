package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.OutpatientConsultation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OutpatientConsultationRepository extends JpaRepository<OutpatientConsultation, Long> {

    List<OutpatientConsultation> findByVisitIdOrderByRecordedAtDescIdDesc(Long visitId);

    List<OutpatientConsultation> findByPatientIdOrderByRecordedAtDescIdDesc(Long patientId);
}
