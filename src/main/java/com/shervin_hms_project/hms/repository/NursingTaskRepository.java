package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.NursingTask;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface NursingTaskRepository extends JpaRepository<NursingTask, Long> {

    List<NursingTask> findByAdmissionIdOrderByDueAtAsc(Long admissionId);

    List<NursingTask> findByAdmission_StatusOrderByDueAtAsc(AdmissionStatus status);

    List<NursingTask> findByAdmissionIdIn(Collection<Long> admissionIds);

    Optional<NursingTask> findByTreatmentPlanItemId(Long treatmentPlanItemId);

    @Query("select x.treatmentPlanItem.id from NursingTask x where x.admission.id = :admissionId and x.treatmentPlanItem is not null")
    Set<Long> findPlanItemIds(@Param("admissionId") Long admissionId);

    @Query("select x.admission.id from NursingTask x where x.id = :id")
    Optional<Long> findAdmissionId(@Param("id") Long id);

    /** Lowest first, so everyone locks admissions in the same order. */
    @Query("select distinct x.admission.id from NursingTask x where x.id in :ids order by x.admission.id")
    List<Long> findAdmissionIds(@Param("ids") Collection<Long> ids);
}
