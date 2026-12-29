package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.Ward;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WardRepository extends JpaRepository<Ward, Long> {

    List<Ward> findAllByOrderByNameAsc();

    Optional<Ward> findByNameIgnoreCase(String name);
}
