package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.NurseSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface NurseScheduleRepository extends JpaRepository<NurseSchedule, Long> {

    /** Every schedule that is in use on a day of the period. */
    @Query("""
            select distinct s from NurseSchedule s left join fetch s.days join fetch s.ward
            where s.startsOn <= :to and (s.endsOn is null or s.endsOn >= :from)""")
    List<NurseSchedule> findInUse(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select s from NurseSchedule s where s.nurseProfile.id = :nurseId and (s.endsOn is null or s.endsOn >= :day) order by s.startsOn")
    List<NurseSchedule> findEndingFrom(@Param("nurseId") Long nurseProfileId, @Param("day") LocalDate day);

    @Query("select distinct s from NurseSchedule s left join fetch s.days join fetch s.ward where s.endsOn is null or s.endsOn >= :day order by s.startsOn")
    List<NurseSchedule> findAllEndingFrom(@Param("day") LocalDate day);
}
