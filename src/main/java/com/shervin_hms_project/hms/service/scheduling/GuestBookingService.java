package com.shervin_hms_project.hms.service.scheduling;

import com.shervin_hms_project.hms.dto.scheduling.GuestBookingOptions.Confirmation;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingOptions.Day;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingOptions.Days;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingOptions.DepartmentOption;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingOptions.DoctorOption;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingOptions.Slot;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingRequest;
import com.shervin_hms_project.hms.entity.Appointment;
import com.shervin_hms_project.hms.entity.Department;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.PhysicianSchedule;
import com.shervin_hms_project.hms.entity.StaffAbsence;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.AppointmentRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.PhysicianScheduleRepository;
import com.shervin_hms_project.hms.repository.StaffAbsenceRepository;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;

/** Booking by guests, without signing in. It never creates or reads a patient record. */
@Service
@RequiredArgsConstructor
public class GuestBookingService {

    /** How far ahead a guest can book. */
    static final int DAYS_AHEAD = 90;
    private static final List<String> DAY_ORDER = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    private final PhysicianScheduleRepository scheduleRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final AppointmentService appointmentService;
    private final StaffAbsenceRepository staffAbsenceRepository;

    private record DoctorDay(Long doctorProfileId, LocalDate date) {
    }

    @Transactional(readOnly = true)
    public List<DepartmentOption> getDepartments() {
        Map<Department, Long> doctors = scheduleRepository.findBookableOnline().stream()
                .map(PhysicianSchedule::getDoctorProfile)
                .distinct()
                .collect(Collectors.groupingBy(GuestBookingService::departmentOf, Collectors.counting()));
        return doctors.entrySet().stream()
                .map(entry -> new DepartmentOption(entry.getKey().getId(), entry.getKey().getName(), entry.getValue()))
                .sorted(Comparator.comparing(DepartmentOption::name))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DoctorOption> getDoctors(Long departmentId) {
        Map<DoctorProfile, List<PhysicianSchedule>> byDoctor = schedules(departmentId, null).stream()
                .collect(Collectors.groupingBy(PhysicianSchedule::getDoctorProfile));
        return byDoctor.entrySet().stream()
                .map(entry -> {
                    DoctorProfile doctor = entry.getKey();
                    Set<String> days = entry.getValue().stream()
                            .flatMap(schedule -> schedule.getDays().stream())
                            .collect(Collectors.toSet());
                    List<String> orderedDays = DAY_ORDER.stream().filter(days::contains).toList();
                    return new DoctorOption(doctor.getId(), PersonNames.of(doctor.getEmployee()), doctor.getSpecialty(),
                            departmentOf(doctor).getName(), orderedDays);
                })
                .sorted(Comparator.comparing(DoctorOption::name))
                .toList();
    }

    /** The days of a month on which the doctor, or any doctor of the department, has a clinic. */
    @Transactional(readOnly = true)
    public Days getDays(Long departmentId, Long doctorProfileId, YearMonth month) {
        LocalDate today = LocalDate.now();
        LocalDate lastDate = today.plusDays(DAYS_AHEAD);
        LocalDate from = month.atDay(1).isBefore(today) ? today : month.atDay(1);
        LocalDate to = month.atEndOfMonth().isAfter(lastDate) ? lastDate : month.atEndOfMonth();
        if (from.isAfter(to)) {
            return new Days(lastDate, List.of());
        }
        List<PhysicianSchedule> schedules = schedules(departmentId, doctorProfileId);
        Map<DoctorDay, List<Appointment>> taken = takenTimes(schedules, from, to);
        List<StaffAbsence> absences = staffAbsenceRepository.findActiveBetween(from, to);
        List<Day> days = from.datesUntil(to.plusDays(1))
                .filter(date -> schedules.stream().anyMatch(schedule -> isOn(schedule, date, absences)))
                .map(date -> new Day(date, !freeSlots(schedules, date, taken, absences).isEmpty()))
                .toList();
        return new Days(lastDate, days);
    }

    @Transactional(readOnly = true)
    public List<Slot> getSlots(Long departmentId, Long doctorProfileId, LocalDate date) {
        List<PhysicianSchedule> schedules = schedules(departmentId, doctorProfileId);
        return freeSlots(schedules, date, takenTimes(schedules, date, date), staffAbsenceRepository.findActiveBetween(date, date));
    }

    @Transactional
    public Confirmation book(GuestBookingRequest request) {
        doctorProfileRepository.findByIdForUpdate(request.doctorProfileId());
        List<PhysicianSchedule> schedules = scheduleRepository.findBookableOnline().stream()
                .filter(schedule -> schedule.getDoctorProfile().getId().equals(request.doctorProfileId()))
                .toList();
        if (schedules.isEmpty()) {
            throw new HmsDomainException(BAD_REQUEST, "This physician does not take online bookings");
        }
        Slot free = freeSlots(schedules, request.date(), takenTimes(schedules, request.date(), request.date()),
                staffAbsenceRepository.findActiveBetween(request.date(), request.date())).stream()
                .filter(slot -> slot.time().equals(request.time()))
                .findFirst()
                .orElseThrow(() -> new HmsDomainException(CONFLICT, "That time is no longer available. Choose another one."));
        DoctorProfile doctor = schedules.getFirst().getDoctorProfile();
        Appointment booked = appointmentService.bookGuest(doctor, request, free.minutes());
        return new Confirmation(booked.getAppointmentNo(), PersonNames.of(doctor.getEmployee()),
                departmentOf(doctor).getName(), booked.getDate(), booked.getTime(), booked.getStatus());
    }

    private List<PhysicianSchedule> schedules(Long departmentId, Long doctorProfileId) {
        return scheduleRepository.findBookableOnline().stream()
                .filter(schedule -> departmentOf(schedule.getDoctorProfile()).getId().equals(departmentId))
                .filter(schedule -> doctorProfileId == null || schedule.getDoctorProfile().getId().equals(doctorProfileId))
                .toList();
    }

    private Map<DoctorDay, List<Appointment>> takenTimes(List<PhysicianSchedule> schedules, LocalDate from, LocalDate to) {
        Set<Long> doctorIds = schedules.stream().map(schedule -> schedule.getDoctorProfile().getId()).collect(Collectors.toSet());
        return appointmentRepository.findByDoctorProfileIdInAndDateBetweenAndStatusNotIn(
                        doctorIds, from, to, AppointmentServiceImpl.NON_BLOCKING_STATUSES).stream()
                .collect(Collectors.groupingBy(
                        appointment -> new DoctorDay(appointment.getDoctorProfile().getId(), appointment.getDate())));
    }

    /** One slot for each free time. When several doctors are free, the one with the fewest visits that day gets it. */
    private List<Slot> freeSlots(List<PhysicianSchedule> schedules, LocalDate date, Map<DoctorDay, List<Appointment>> taken,
                                 List<StaffAbsence> absences) {
        LocalDateTime now = LocalDateTime.now();
        if (date.isBefore(now.toLocalDate()) || date.isAfter(now.toLocalDate().plusDays(DAYS_AHEAD))) {
            return List.of();
        }
        List<PhysicianSchedule> leastBusyFirst = new ArrayList<>(schedules);
        leastBusyFirst.sort(Comparator.comparingInt(schedule -> taken(taken, schedule, date).size()));
        Map<LocalTime, Slot> slots = new TreeMap<>();
        for (PhysicianSchedule schedule : leastBusyFirst) {
            if (!isOn(schedule, date, absences)) {
                continue;
            }
            DoctorProfile doctor = schedule.getDoctorProfile();
            for (LocalTime time : AppointmentServiceImpl.openTimes(List.of(schedule), date).keySet()) {
                if (date.atTime(time).isAfter(now) && !AppointmentServiceImpl.overlapsAny(taken(taken, schedule, date), time, schedule.getSlotMinutes())) {
                    slots.putIfAbsent(time, new Slot(time, schedule.getSlotMinutes(), doctor.getId(), PersonNames.of(doctor.getEmployee())));
                }
            }
        }
        return List.copyOf(slots.values());
    }

    private static List<Appointment> taken(Map<DoctorDay, List<Appointment>> taken, PhysicianSchedule schedule, LocalDate date) {
        return taken.getOrDefault(new DoctorDay(schedule.getDoctorProfile().getId(), date), List.of());
    }

    /** The doctor has a clinic that day and is not on leave. */
    private static boolean isOn(PhysicianSchedule schedule, LocalDate date, List<StaffAbsence> absences) {
        Long employeeId = schedule.getDoctorProfile().getEmployee().getId();
        return schedule.getDays().contains(date.getDayOfWeek().name().substring(0, 3))
                && absences.stream().noneMatch(absence -> absence.getEmployee().getId().equals(employeeId) && absence.includes(date));
    }

    private static Department departmentOf(DoctorProfile doctor) {
        return doctor.getEmployee().getDepartment();
    }
}
