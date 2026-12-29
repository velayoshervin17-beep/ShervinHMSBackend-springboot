package com.shervin_hms_project.hms.service.nursing;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.admission.BedLocation;
import com.shervin_hms_project.hms.dto.nursing.MyShiftsResponse;
import com.shervin_hms_project.hms.dto.nursing.NurseDayRequest;
import com.shervin_hms_project.hms.dto.nursing.NurseScheduleRequest;
import com.shervin_hms_project.hms.dto.nursing.NurseWeekResponse;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.NurseAssignment;
import com.shervin_hms_project.hms.entity.NurseCover;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.NurseSchedule;
import com.shervin_hms_project.hms.entity.NurseScheduleChange;
import com.shervin_hms_project.hms.entity.Ward;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.NurseAssignmentRepository;
import com.shervin_hms_project.hms.repository.NurseCoverRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.repository.NurseScheduleChangeRepository;
import com.shervin_hms_project.hms.repository.NurseScheduleRepository;
import com.shervin_hms_project.hms.repository.WardRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.util.NursingSchedule;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/** The weekly shifts of nurses, and single days that differ from them. */
@Service
@RequiredArgsConstructor
public class NurseScheduleService {

    private static final String MODULE = "NURSE_ASSIGNMENTS";
    private static final Set<String> WEEKDAYS = Set.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");
    private static final int DAYS_SHOWN = 7;
    private static final int MY_DAYS_SHOWN = 14;

    private final NurseScheduleRepository scheduleRepository;
    private final NurseScheduleChangeRepository changeRepository;
    private final NurseProfileRepository nurseProfileRepository;
    private final NurseAssignmentRepository assignmentRepository;
    private final NurseCoverRepository coverRepository;
    private final WardRepository wardRepository;
    private final NurseDutyService dutyService;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public NurseWeekResponse getWeek(LocalDate from) {
        LocalDate to = from.plusDays(DAYS_SHOWN - 1);
        NurseCalendar calendar = dutyService.calendar(from, to);
        Map<Long, List<NurseCover>> covers = coverRepository.findByActiveTrueAndDateBetween(from, to).stream()
                .collect(Collectors.groupingBy(cover -> cover.getNurseProfile().getId()));
        Map<Long, List<NurseSchedule>> schedules = scheduleRepository.findAllEndingFrom(from).stream()
                .collect(Collectors.groupingBy(schedule -> schedule.getNurseProfile().getId()));
        return new NurseWeekResponse(from, to, nurseProfileRepository.findActive().stream()
                .map(nurse -> new NurseWeekResponse.NurseRow(nurse.getId(), PersonNames.of(nurse.getEmployee()),
                        schedules.getOrDefault(nurse.getId(), List.of()).stream().findFirst().map(this::toResponse).orElse(null),
                        from.datesUntil(to.plusDays(1))
                                .map(date -> toDay(nurse, date, calendar, covers.getOrDefault(nurse.getId(), List.of())))
                                .toList()))
                .toList());
    }

    private NurseWeekResponse.Day toDay(NurseProfile nurse, LocalDate date, NurseCalendar calendar, List<NurseCover> covers) {
        Optional<NurseCalendar.WorkDay> day = calendar.dayOf(nurse, date);
        Ward ward = day.map(NurseCalendar.WorkDay::ward).orElse(null);
        return new NurseWeekResponse.Day(date, day.isPresent(), day.map(NurseCalendar.WorkDay::shift).orElse(null),
                ward == null ? null : ward.getId(), ward == null ? null : ward.getName(),
                day.map(NurseCalendar.WorkDay::changed).orElse(false), calendar.isAway(nurse, date),
                (int) covers.stream().filter(cover -> cover.getDate().equals(date)).count());
    }

    private NurseWeekResponse.WeeklySchedule toResponse(NurseSchedule schedule) {
        return new NurseWeekResponse.WeeklySchedule(schedule.getWard().getId(), schedule.getWard().getName(),
                schedule.getStartsOn(), schedule.getEndsOn(), Map.copyOf(schedule.getDays()));
    }

    /** The coming two weeks of the signed-in nurse. */
    @Transactional(readOnly = true)
    public MyShiftsResponse getMine() {
        Employee employee = currentUserService.requireUser().getEmployee();
        NurseProfile nurse = employee == null ? null : nurseProfileRepository.findByEmployeeId(employee.getId()).orElse(null);
        if (nurse == null) {
            return new MyShiftsResponse(false, List.of());
        }
        LocalDate from = NursingSchedule.shiftDay(LocalDateTime.now());
        LocalDate to = from.plusDays(MY_DAYS_SHOWN - 1);
        Map<Long, Admission> admissions = Stream.concat(
                        assignmentRepository.findByNurseProfileIdAndActiveTrue(nurse.getId()).stream().map(NurseAssignment::getAdmission),
                        coverRepository.findByActiveTrueAndNurseProfileIdAndDateBetween(nurse.getId(), from, to).stream().map(NurseCover::getAdmission))
                .collect(Collectors.toMap(Admission::getId, admission -> admission, (one, same) -> one, LinkedHashMap::new));
        NurseDuty duty = dutyService.load(admissions.keySet(), from, to);
        return new MyShiftsResponse(!scheduleRepository.findEndingFrom(nurse.getId(), from).isEmpty(), from.datesUntil(to.plusDays(1))
                .map(date -> new MyShiftsResponse.Day(date, duty.calendar().isAway(nurse, date), shiftsOf(nurse, date, duty, admissions)))
                .toList());
    }

    private List<MyShiftsResponse.Shift> shiftsOf(NurseProfile nurse, LocalDate date, NurseDuty duty, Map<Long, Admission> admissions) {
        if (duty.calendar().isAway(nurse, date)) {
            return List.of();
        }
        Optional<NurseCalendar.WorkDay> day = duty.calendar().dayOf(nurse, date);
        List<MyShiftsResponse.Shift> shifts = new ArrayList<>();
        for (String shift : NursingSchedule.SHIFTS) {
            List<MyShiftsResponse.ShiftPatient> patients = admissions.values().stream()
                    .flatMap(admission -> duty.on(admission.getId(), date, shift).stream()
                            .filter(onDuty -> onDuty.nurse().getId().equals(nurse.getId()))
                            .map(onDuty -> new MyShiftsResponse.ShiftPatient(admission.getId(), PersonNames.of(admission.getPatient()),
                                    BedLocation.of(admission.getBed()), onDuty.cover() != null,
                                    onDuty.coveringFor() == null ? null : PersonNames.of(onDuty.coveringFor().getEmployee()))))
                    .toList();
            Ward ward = day.filter(work -> shift.equals(work.shift())).map(NurseCalendar.WorkDay::ward).orElse(null);
            if (ward != null || !patients.isEmpty()) {
                shifts.add(new MyShiftsResponse.Shift(shift, ward == null ? null : ward.getName(), patients));
            }
        }
        return shifts;
    }

    /** Replaces the schedule from the first day on. What the nurse worked before that day stays as it was. */
    @Transactional
    public NurseWeekResponse.WeeklySchedule saveSchedule(Long nurseProfileId, NurseScheduleRequest request) {
        NurseProfile nurse = lockNurse(nurseProfileId);
        request.days().forEach((day, shift) -> {
            if (!WEEKDAYS.contains(day)) {
                throw new HmsDomainException(BAD_REQUEST, "Choose the working days from Monday to Sunday");
            }
            ShiftValues.require(shift);
        });
        if (request.startsOn().isBefore(LocalDate.now())) {
            throw new HmsDomainException(BAD_REQUEST, "A schedule can start today or later");
        }
        Ward ward = findWard(request.wardId());

        for (NurseSchedule earlier : scheduleRepository.findEndingFrom(nurseProfileId, request.startsOn())) {
            if (earlier.getStartsOn().isBefore(request.startsOn())) {
                earlier.setEndsOn(request.startsOn().minusDays(1));
            } else {
                scheduleRepository.delete(earlier);
            }
        }
        scheduleRepository.flush();
        NurseSchedule saved = scheduleRepository.save(NurseSchedule.builder()
                .nurseProfile(nurse).ward(ward).startsOn(request.startsOn()).days(new HashMap<>(request.days())).build());
        audit("SAVE_NURSE_SCHEDULE", "NURSE_SCHEDULE", saved.getId(), "Saved the weekly schedule of " + PersonNames.of(nurse.getEmployee()),
                Map.of("nurseProfileId", nurseProfileId, "wardId", ward.getId(), "startsOn", request.startsOn().toString(),
                        "days", new TreeMap<>(request.days()).toString()));
        return toResponse(saved);
    }

    @Transactional
    public void changeDay(Long nurseProfileId, LocalDate date, NurseDayRequest request) {
        NurseProfile nurse = lockNurse(nurseProfileId);
        requireNotPast(date);
        Ward ward = null;
        if (request.shift() != null) {
            ShiftValues.require(request.shift());
            if (request.wardId() == null) {
                throw new HmsDomainException(BAD_REQUEST, "Choose the ward");
            }
            ward = findWard(request.wardId());
        }
        NurseScheduleChange change = changeRepository.findByNurseProfileIdAndDate(nurseProfileId, date)
                .orElseGet(() -> NurseScheduleChange.builder().nurseProfile(nurse).date(date).build());
        change.setShift(request.shift());
        change.setWard(ward);
        NurseScheduleChange saved = changeRepository.save(change);
        audit("CHANGE_NURSE_DAY", "NURSE_SCHEDULE_CHANGE", saved.getId(), "Changed one day of " + PersonNames.of(nurse.getEmployee()),
                Map.of("nurseProfileId", nurseProfileId, "date", date.toString(), "shift", request.shift() == null ? "OFF" : request.shift()));
    }

    /** The day follows the weekly schedule again. */
    @Transactional
    public void clearDay(Long nurseProfileId, LocalDate date) {
        requireNotPast(date);
        NurseScheduleChange change = changeRepository.findByNurseProfileIdAndDate(nurseProfileId, date)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "This day already follows the weekly schedule"));
        changeRepository.delete(change);
        audit("CLEAR_NURSE_DAY", "NURSE_SCHEDULE_CHANGE", change.getId(), "One day follows the weekly schedule again",
                Map.of("nurseProfileId", nurseProfileId, "date", date.toString()));
    }

    private static void requireNotPast(LocalDate date) {
        if (date.isBefore(NursingSchedule.shiftDay(LocalDateTime.now()))) {
            throw new HmsDomainException(BAD_REQUEST, "Only today and later days can be changed");
        }
    }

    /** Locks the nurse, so two people cannot save a schedule for them at once. */
    private NurseProfile lockNurse(Long nurseProfileId) {
        return nurseProfileRepository.findByIdForUpdate(nurseProfileId)
                .filter(nurse -> Boolean.TRUE.equals(nurse.getActive()))
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Active nurse profile not found"));
    }

    private Ward findWard(Long wardId) {
        return wardRepository.findById(wardId)
                .filter(ward -> Boolean.TRUE.equals(ward.getActive()))
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Active ward not found"));
    }

    private void audit(String action, String entityType, Long entityId, String description, Map<String, Object> newValues) {
        auditService.log(AuditLogRequest.builder().module(MODULE).action(action).entityType(entityType).entityId(entityId)
                .description(description).newValues(newValues).build());
    }
}
