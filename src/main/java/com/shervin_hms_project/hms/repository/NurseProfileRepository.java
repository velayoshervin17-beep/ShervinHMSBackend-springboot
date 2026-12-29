package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.NurseProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;

public interface NurseProfileRepository extends JpaRepository<NurseProfile, Long> {

    @Query("select p from NurseProfile p join fetch p.employee e left join fetch e.department where p.active = true order by e.lastName, e.firstName")
    List<NurseProfile> findActive();

    Optional<NurseProfile> findByEmployeeId(Long employeeId);

    List<NurseProfile> findByEmployeeIdIn(Collection<Long> employeeIds);

    boolean existsByEmployeeId(Long employeeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from NurseProfile p where p.id = :id")
    Optional<NurseProfile> findByIdForUpdate(@Param("id") Long id);
}
