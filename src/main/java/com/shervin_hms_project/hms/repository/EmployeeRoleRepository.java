package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.EmployeeRole;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EmployeeRoleRepository extends JpaRepository<EmployeeRole, Long> {

    @Override
    @EntityGraph(attributePaths = {"role"})
    Optional<EmployeeRole> findById(Long employeeId);

    @EntityGraph(attributePaths = {"role"})
    Optional<EmployeeRole> findByEmployeeId(Long employeeId);

    @EntityGraph(attributePaths = {"role"})
    List<EmployeeRole> findByEmployeeIdIn(Collection<Long> employeeIds);

    boolean existsByEmployeeId(Long employeeId);

    @Override
    @EntityGraph(attributePaths = {"employee", "role"})
    List<EmployeeRole> findAll();
}
