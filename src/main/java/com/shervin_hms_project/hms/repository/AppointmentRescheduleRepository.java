package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.AppointmentReschedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AppointmentRescheduleRepository extends JpaRepository<AppointmentReschedule, Long> {

    List<AppointmentReschedule> findByAppointmentIdOrderByIdDesc(Long appointmentId);
}
