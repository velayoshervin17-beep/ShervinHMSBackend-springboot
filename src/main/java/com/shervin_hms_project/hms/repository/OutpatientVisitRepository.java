package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.OutpatientVisit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface OutpatientVisitRepository extends JpaRepository<OutpatientVisit, Long>,
        JpaSpecificationExecutor<OutpatientVisit> {

    Optional<OutpatientVisit> findByAppointmentId(Long appointmentId);

    List<OutpatientVisit> findByPatientIdOrderByStartedAtDescIdDesc(Long patientId);
}
