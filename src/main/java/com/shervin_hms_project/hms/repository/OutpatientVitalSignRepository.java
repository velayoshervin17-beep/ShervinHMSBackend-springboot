package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.OutpatientVitalSign;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OutpatientVitalSignRepository extends JpaRepository<OutpatientVitalSign, Long> {

    List<OutpatientVitalSign> findByVisitIdOrderByRecordedAtDescIdDesc(Long visitId);

    Optional<OutpatientVitalSign> findFirstByVisitIdOrderByRecordedAtDescIdDesc(Long visitId);
}
