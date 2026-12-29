package com.shervin_hms_project.hms.config;

import com.shervin_hms_project.hms.dto.scheduling.CreatePhysicianScheduleRequest;
import com.shervin_hms_project.hms.dto.scheduling.PhysicianScheduleResponse;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.SeedHistory;
import com.shervin_hms_project.hms.enums.AppointmentStatus;
import com.shervin_hms_project.hms.repository.AppointmentRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.SeedHistoryRepository;
import com.shervin_hms_project.hms.service.scheduling.PhysicianScheduleService;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Gives the sample doctor of {@link DemoDataSeeder} clinics on Monday, Wednesday and Friday, on a database that was
 * filled when the doctor still had one every day. The hours stay, and so do appointments that are already booked.
 * Runs once per database, so a later change of the schedule in the app is kept.
 */
@Component
@Order(4)
@ConditionalOnProperty(name = "app.seed.demo.enabled", havingValue = "true")
@RequiredArgsConstructor
public class ClinicDaysSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ClinicDaysSeeder.class);
    private static final String SEEDER = "SAMPLE_DOCTOR_CLINIC_DAYS";
    /** The licence number DemoDataSeeder gives the sample doctor. */
    private static final String SAMPLE_DOCTOR = "TEST-DOC-1";

    private final SeedHistoryRepository seedHistoryRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final AppointmentRepository appointmentRepository;
    private final PhysicianScheduleService scheduleService;
    private final TransactionTemplate transaction;

    @Value("${spring.datasource.url}")
    private String databaseUrl;

    @Override
    public void run(String... args) {
        if (seedHistoryRepository.existsById(SEEDER)) {
            return;
        }
        DemoDataSeeder.requireLocalDatabase(databaseUrl);
        transaction.executeWithoutResult(status -> changeDays());
    }

    private void changeDays() {
        Optional<DoctorProfile> doctor = doctorProfileRepository.findAll().stream()
                .filter(profile -> SAMPLE_DOCTOR.equals(profile.getLicenseNo()))
                .findFirst();
        List<PhysicianScheduleResponse> open = doctor.stream()
                .flatMap(profile -> scheduleService.getSchedules(profile.getId()).stream())
                .filter(PhysicianScheduleResponse::active)
                .toList();
        if (open.size() != 1) {
            log.warn("The sample doctor has {} open schedules instead of one. Clinic days are not changed", open.size());
            return;
        }
        PhysicianScheduleResponse schedule = open.getFirst();
        if (!schedule.days().equals(DemoDataSeeder.CLINIC_DAYS)) {
            scheduleService.updateSchedule(schedule.doctorProfileId(), schedule.id(), new CreatePhysicianScheduleRequest(
                    DemoDataSeeder.CLINIC_DAYS, schedule.startTime(), schedule.endTime(), schedule.slotMinutes(), schedule.room(), true));
            log.info("{} now has clinics on Monday, Wednesday and Friday only", PersonNames.of(doctor.get().getEmployee()));
            logBookingsOnOtherDays(schedule.doctorProfileId());
        }
        seedHistoryRepository.save(new SeedHistory(SEEDER));
    }

    private void logBookingsOnOtherDays(Long doctorProfileId) {
        LocalDate today = LocalDate.now();
        appointmentRepository.findByDoctorProfileIdInAndDateBetweenAndStatusNotIn(List.of(doctorProfileId), today, today.plusYears(1),
                        List.of(AppointmentStatus.CANCELLED, AppointmentStatus.NO_SHOW, AppointmentStatus.COMPLETED)).stream()
                .filter(booked -> !DemoDataSeeder.CLINIC_DAYS.contains(booked.getDate().getDayOfWeek().name().substring(0, 3)))
                .forEach(booked -> log.info("Kept appointment {} on {} at {}, outside the new clinic days",
                        booked.getAppointmentNo(), booked.getDate(), booked.getTime()));
    }
}
