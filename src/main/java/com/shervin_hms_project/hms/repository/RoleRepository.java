package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.Role;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(String name);

    @EntityGraph(attributePaths = {"permissions"})
    @Query("select distinct r from Role r where r.id = :id")
    Optional<Role> findDetailedById(@Param("id") Long id);
}
