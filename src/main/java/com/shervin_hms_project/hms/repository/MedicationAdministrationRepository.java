package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.MedicationAdministration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface MedicationAdministrationRepository extends JpaRepository<MedicationAdministration, Long> {

    boolean existsByMedicationOrderIdAndDoseDateAndScheduledTime(
            Long medicationOrderId, LocalDate doseDate, LocalTime scheduledTime);

    List<MedicationAdministration> findByMedicationOrder_Admission_IdAndDoseDate(Long admissionId, LocalDate doseDate);

    List<MedicationAdministration> findByMedicationOrder_Admission_IdOrderByAdministeredAtDescIdDesc(Long admissionId);
}
