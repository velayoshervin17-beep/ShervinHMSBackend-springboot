package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.NurseScheduleChange;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface NurseScheduleChangeRepository extends JpaRepository<NurseScheduleChange, Long> {

    List<NurseScheduleChange> findByDateBetween(LocalDate from, LocalDate to);

    Optional<NurseScheduleChange> findByNurseProfileIdAndDate(Long nurseProfileId, LocalDate date);
}
