package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.NursingTaskRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface NursingTaskRecordRepository extends JpaRepository<NursingTaskRecord, Long> {

    List<NursingTaskRecord> findByNursingTaskIdOrderByIdDesc(Long nursingTaskId);

    @Query("select r from NursingTaskRecord r where r.id in "
            + "(select max(x.id) from NursingTaskRecord x where x.nursingTask.id in :taskIds group by x.nursingTask.id)")
    List<NursingTaskRecord> findLatest(@Param("taskIds") Collection<Long> taskIds);
}
