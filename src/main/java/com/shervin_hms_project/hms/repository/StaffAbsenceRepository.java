package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.StaffAbsence;
import com.shervin_hms_project.hms.enums.StaffAbsenceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;

public interface StaffAbsenceRepository extends JpaRepository<StaffAbsence, Long> {

    @Query("""
            select a from StaffAbsence a
            where a.status = com.shervin_hms_project.hms.enums.StaffAbsenceStatus.ACTIVE
              and a.firstDay <= :to and a.lastDay >= :from
            order by a.firstDay, a.id""")
    List<StaffAbsence> findActiveBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select a from StaffAbsence a
            where a.status in :statuses and a.employee.id = :employeeId
              and a.firstDay <= :to and a.lastDay >= :from
            order by a.firstDay, a.id""")
    List<StaffAbsence> findOverlapping(@Param("employeeId") Long employeeId, @Param("statuses") Collection<StaffAbsenceStatus> statuses, @Param("from") LocalDate from, @Param("to") LocalDate to);

    default List<StaffAbsence> findActiveOf(Long employeeId, LocalDate from, LocalDate to) {
        return findOverlapping(employeeId, List.of(StaffAbsenceStatus.ACTIVE), from, to);
    }

    @Query("select a from StaffAbsence a join fetch a.employee where a.status = :status and a.lastDay >= :day order by a.firstDay, a.id")
    List<StaffAbsence> findEndingFrom(@Param("status") StaffAbsenceStatus status, @Param("day") LocalDate day);

    @Query("select a from StaffAbsence a join fetch a.employee where a.status = :status and a.lastDay < :day order by a.firstDay desc, a.id desc limit 200")
    List<StaffAbsence> findEndedBefore(@Param("status") StaffAbsenceStatus status, @Param("day") LocalDate day);

    @Query("select a from StaffAbsence a join fetch a.employee where a.status in :statuses order by a.firstDay desc, a.id desc limit 200")
    List<StaffAbsence> findLatest(@Param("statuses") Collection<StaffAbsenceStatus> statuses);

    @Query("select a from StaffAbsence a join fetch a.employee where a.status = :status order by a.firstDay, a.id")
    List<StaffAbsence> findWaiting(@Param("status") StaffAbsenceStatus status);

    List<StaffAbsence> findTop50ByEmployeeIdOrderByFirstDayDescIdDesc(Long employeeId);

    @Query("select a from StaffAbsence a where a.id = :id")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StaffAbsence> findByIdForUpdate(@Param("id") Long id);
}
