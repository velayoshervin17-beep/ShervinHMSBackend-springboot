package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.NursingTaskOpenTime;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface NursingTaskOpenTimeRepository extends JpaRepository<NursingTaskOpenTime, Long> {

    boolean existsByNursingTaskId(Long nursingTaskId);

    boolean existsByNursingTaskIdAndDueAt(Long nursingTaskId, LocalDateTime dueAt);

    void deleteByNursingTaskIdAndDueAt(Long nursingTaskId, LocalDateTime dueAt);

    List<NursingTaskOpenTime> findByNursingTaskIdIn(Collection<Long> nursingTaskIds);
}
