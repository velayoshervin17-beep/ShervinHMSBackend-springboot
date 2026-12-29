package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.PhysicianSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PhysicianScheduleRepository extends JpaRepository<PhysicianSchedule, Long> {

    List<PhysicianSchedule> findByDoctorProfileIdOrderByStartTimeAscIdAsc(Long doctorProfileId);

    @Query("""
            select distinct s
            from PhysicianSchedule s
            join s.days d
            where s.doctorProfile.id = :doctorProfileId
              and s.active = true
              and upper(d) = upper(:dayOfWeek)
            """)
    List<PhysicianSchedule> findActiveByDoctorProfileIdAndDayOfWeek(
            @Param("doctorProfileId") Long doctorProfileId,
            @Param("dayOfWeek") String dayOfWeek);

    /** Schedules that guests can book: the doctor is at work and has a department. */
    @Query("""
            select distinct s
            from PhysicianSchedule s
            join fetch s.days
            join fetch s.doctorProfile p
            join fetch p.employee e
            join fetch e.department
            where s.active = true
              and p.active = true
              and e.employmentStatus = 'ACTIVE'
            order by e.lastName, e.firstName, s.id
            """)
    List<PhysicianSchedule> findBookableOnline();

    @Query("""
            select distinct s
            from PhysicianSchedule s
            join fetch s.days
            join fetch s.doctorProfile p
            where s.active = true
              and p.active = true
            """)
    List<PhysicianSchedule> findActiveForActiveDoctors();
}
