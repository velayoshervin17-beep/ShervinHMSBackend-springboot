package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.DoctorProfile;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DoctorProfileRepository extends JpaRepository<DoctorProfile, Long> {

    @Query("select p from DoctorProfile p join fetch p.employee e left join fetch e.department where p.active = true order by e.lastName, e.firstName")
    List<DoctorProfile> findActive();

    /** Locks the doctor, so two bookings cannot take overlapping times at once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from DoctorProfile p where p.id = :id")
    Optional<DoctorProfile> findByIdForUpdate(@Param("id") Long id);

    Optional<DoctorProfile> findByEmployeeId(Long employeeId);

    List<DoctorProfile> findByEmployeeIdIn(Collection<Long> employeeIds);

    boolean existsByEmployeeId(Long employeeId);
}
