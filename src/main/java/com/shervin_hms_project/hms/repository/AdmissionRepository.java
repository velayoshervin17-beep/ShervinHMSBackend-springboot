package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.enums.Sex;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface AdmissionRepository extends JpaRepository<Admission, Long>, JpaSpecificationExecutor<Admission> {

    Optional<Admission> findByAdmissionNo(String admissionNo);

    List<Admission> findByPatientId(Long patientId);

    boolean existsByBedIdAndStatus(Long bedId, AdmissionStatus status);

    boolean existsByPatientIdAndStatus(Long patientId, AdmissionStatus status);

    boolean existsByBedRoomWardIdAndStatus(Long wardId, AdmissionStatus status);

    boolean existsByBedRoomIdAndStatus(Long roomId, AdmissionStatus status);

    @Query("select a.bed.id from Admission a where a.status = :status")
    Set<Long> findBedIdsByStatus(@Param("status") AdmissionStatus status);

    @Query("""
            select a from Admission a
            join fetch a.patient
            join fetch a.attendingDoctor d
            join fetch d.employee
            where a.status = :status and a.bed.room.ward.id = :wardId
            """)
    List<Admission> findByWardAndStatus(@Param("wardId") Long wardId, @Param("status") AdmissionStatus status);

    /** One row for each patient in these rooms now: the room and the patient's sex. */
    @Query("""
            select a.bed.room.id as roomId, a.patient.sex as sex from Admission a
            where a.status = com.shervin_hms_project.hms.enums.AdmissionStatus.ADMITTED and a.bed.room.id in :roomIds
            order by a.patient.sex
            """)
    List<Roommate> findRoommates(@Param("roomIds") Collection<Long> roomIds);

    interface Roommate {

        Long getRoomId();

        Sex getSex();
    }

    @Query("select a.id from Admission a where a.admissionRequest.id = :requestId")
    Optional<Long> findIdByAdmissionRequestId(@Param("requestId") Long requestId);

    long countByStatus(AdmissionStatus status);

    boolean existsByAdmissionRequestId(Long admissionRequestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Admission a where a.id = :id")
    Optional<Admission> findByIdForUpdate(@Param("id") Long id);

    @Query("select a from Admission a join fetch a.patient join fetch a.bed b join fetch b.room r join fetch r.ward where a.status = :status")
    List<Admission> findByStatus(@Param("status") AdmissionStatus status);
}
