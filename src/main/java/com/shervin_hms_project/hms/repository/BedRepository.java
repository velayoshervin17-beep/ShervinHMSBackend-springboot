package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.Bed;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BedRepository extends JpaRepository<Bed, Long> {

    /** Locks the row, so two admissions cannot take it at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bed b where b.id = :id")
    Optional<Bed> findByIdForUpdate(@Param("id") Long id);

    @Query("select b from Bed b join fetch b.room r join fetch r.ward order by b.number")
    List<Bed> findAllWithRoom();

    /** The same rule as BedAvailability.lockFreeBed, for all beds at once. Use 0 when there is no request. */
    @Query("""
            select b from Bed b join fetch b.room r join fetch r.ward w
            where b.status = com.shervin_hms_project.hms.enums.BedStatus.AVAILABLE and r.active = true and w.active = true
              and not exists (select a.id from Admission a where a.bed = b
                  and a.status = com.shervin_hms_project.hms.enums.AdmissionStatus.ADMITTED)
              and not exists (select q.id from AdmissionRequest q where q.reservedBed = b and q.id <> :forRequestId)
            order by w.name, r.number, b.number
            """)
    List<Bed> findFree(@Param("forRequestId") long forRequestId);

    List<Bed> findByRoomWardIdOrderByNumberAsc(Long wardId);

    Optional<Bed> findByRoomIdAndNumberIgnoreCase(Long roomId, String number);
}
