package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.VitalSign;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VitalSignRepository extends JpaRepository<VitalSign, Long> {

    List<VitalSign> findByAdmissionIdOrderByRecordedAtDescIdDesc(Long admissionId);

    Optional<VitalSign> findFirstByAdmissionIdOrderByRecordedAtDescIdDesc(Long admissionId);
}
