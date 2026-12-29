package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.NurseCover;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface NurseCoverRepository extends JpaRepository<NurseCover, Long> {

    List<NurseCover> findByActiveTrueAndAdmissionIdInAndDateBetween(Collection<Long> admissionIds, LocalDate from, LocalDate to);

    List<NurseCover> findByActiveTrueAndNurseProfileIdAndDateBetween(Long nurseProfileId, LocalDate from, LocalDate to);

    List<NurseCover> findByActiveTrueAndAdmissionIdAndDateGreaterThanEqual(Long admissionId, LocalDate day);

    List<NurseCover> findByActiveTrueAndAssignmentIdAndDateGreaterThanEqual(Long assignmentId, LocalDate day);

    List<NurseCover> findByActiveTrueAndAbsenceIdAndDateGreaterThanEqual(Long absenceId, LocalDate day);

    List<NurseCover> findByActiveTrueAndDateBetween(LocalDate from, LocalDate to);
}
