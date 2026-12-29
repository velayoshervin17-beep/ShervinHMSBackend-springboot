package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.dto.scheduling.AppointmentCount;
import com.shervin_hms_project.hms.entity.Appointment;
import com.shervin_hms_project.hms.enums.AppointmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>,
        JpaSpecificationExecutor<Appointment> {

    @Override
    @EntityGraph(attributePaths = {"patient", "doctorProfile.employee.department"})
    Page<Appointment> findAll(Specification<Appointment> matching, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") Long id);

    /** Totals for the calendar and the dashboards. doctorId and department are optional. */
    @Query("""
            select new com.shervin_hms_project.hms.dto.scheduling.AppointmentCount(a.date, d.name, a.status, count(a))
            from Appointment a join a.doctorProfile p join p.employee e left join e.department d
            where a.date between :from and :to
              and (:doctorId is null or p.id = :doctorId)
              and (:department is null or d.name = :department)
            group by a.date, d.name, a.status
            order by a.date, d.name, a.status""")
    List<AppointmentCount> countByDay(@Param("from") LocalDate from, @Param("to") LocalDate to,
                                      @Param("doctorId") Long doctorId, @Param("department") String department);

    /** patientId may be null for a guest. excludedId is the appointment being looked at, or -1. */
    @EntityGraph(attributePaths = {"patient", "doctorProfile.employee.department"})
    @Query("""
            select a from Appointment a left join a.patient p
            where a.date = :date and a.id <> :excludedId and a.status not in :excludedStatuses
              and (p.id = :patientId
                or (lower(p.firstName) = lower(:firstName) and lower(p.lastName) = lower(:lastName)
                    and p.dateOfBirth = :birthDate)
                or (p.id is null and lower(a.guestFirstName) = lower(:firstName)
                    and lower(a.guestLastName) = lower(:lastName) and a.guestBirthDate = :birthDate))
            order by a.time""")
    List<Appointment> findSameDay(@Param("date") LocalDate date, @Param("patientId") Long patientId,
                                  @Param("firstName") String firstName, @Param("lastName") String lastName,
                                  @Param("birthDate") LocalDate birthDate, @Param("excludedId") Long excludedId,
                                  @Param("excludedStatuses") Collection<AppointmentStatus> excludedStatuses);

    long countByDateAndStatusNotIn(LocalDate date, Collection<AppointmentStatus> excludedStatuses);

    boolean existsByAppointmentNo(String appointmentNo);

    List<Appointment> findByDoctorProfileIdInAndDateBetweenAndStatusNotIn(
            Collection<Long> doctorProfileIds,
            LocalDate from,
            LocalDate to,
            Collection<AppointmentStatus> excludedStatuses);

    List<Appointment> findByDoctorProfileIdAndDateAndStatusNotIn(
            Long doctorProfileId,
            LocalDate date,
            Collection<AppointmentStatus> excludedStatuses);

    long countByDoctorProfileIdAndDateBetweenAndStatusIn(
            Long doctorProfileId, LocalDate from, LocalDate to, Collection<AppointmentStatus> statuses);
}
