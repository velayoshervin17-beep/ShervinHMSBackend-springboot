package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.BedAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BedAssignmentRepository extends JpaRepository<BedAssignment, Long> {

    List<BedAssignment> findByAdmissionIdOrderByStartedAtDescIdDesc(Long admissionId);

    Optional<BedAssignment> findByAdmissionIdAndEndedAtIsNull(Long admissionId);
}
