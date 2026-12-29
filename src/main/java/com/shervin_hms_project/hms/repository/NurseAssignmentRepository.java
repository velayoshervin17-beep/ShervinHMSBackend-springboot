package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.NurseAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface NurseAssignmentRepository extends JpaRepository<NurseAssignment, Long> {

    List<NurseAssignment> findByAdmissionIdOrderByAssignedAtDescIdDesc(Long admissionId);

    List<NurseAssignment> findByAdmissionIdAndActiveTrue(Long admissionId);

    List<NurseAssignment> findByAdmissionIdInAndActiveTrue(Collection<Long> admissionIds);

    /** The nurses assigned now, and those whose assignment ended after the given time. */
    @Query("select a from NurseAssignment a where a.admission.id in :admissionIds and (a.active = true or a.endedAt >= :since)"
            + " order by a.id")
    List<NurseAssignment> findActiveOrEndedSince(@Param("admissionIds") Collection<Long> admissionIds, @Param("since") LocalDateTime since);

    List<NurseAssignment> findByNurseProfileIdAndActiveTrue(Long nurseProfileId);
}
