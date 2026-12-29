package com.shervin_hms_project.hms.service.nursing;

import com.shervin_hms_project.hms.dto.admission.BedLocation;
import com.shervin_hms_project.hms.dto.nursing.NurseBoardResponse;
import com.shervin_hms_project.hms.dto.nursing.NurseCandidatesResponse;
import com.shervin_hms_project.hms.dto.nursing.NurseWorkload;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.StaffAbsence;
import com.shervin_hms_project.hms.entity.Ward;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.repository.AdmissionRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.repository.StaffAbsenceRepository;
import com.shervin_hms_project.hms.repository.WardRepository;
import com.shervin_hms_project.hms.service.inpatient.NursingTaskLoad;
import com.shervin_hms_project.hms.util.NursingSchedule;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Who has which patient in a shift, and how much work each nurse has. */
@Service
@RequiredArgsConstructor
public class NurseBoardService {

    private static final int LEAVE_SHOWN_DAYS = 30;

    private final AdmissionRepository admissionRepository;
    private final NurseProfileRepository nurseProfileRepository;
    private final StaffAbsenceRepository absenceRepository;
    private final WardRepository wardRepository;
    private final NurseDutyService dutyService;
    private final NursingTaskLoad taskLoad;

    /** Without a ward, the patients of every ward. */
    @Transactional(readOnly = true)
    public NurseBoardResponse getBoard(Long wardId, LocalDate date, String shift) {
        ShiftValues.require(shift);
        LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate sunday = monday.plusDays(6);
        LocalDate today = NursingSchedule.shiftDay(LocalDateTime.now());
        List<Admission> admissions = admissionRepository.findByStatus(AdmissionStatus.ADMITTED);
        NurseDuty duty = dutyService.load(admissions.stream().map(Admission::getId).toList(), monday, sunday);
        List<LocalDate> week = monday.datesUntil(sunday.plusDays(1)).filter(day -> !day.isBefore(today)).toList();

        List<NurseBoardResponse.BoardPatient> patients = admissions.stream()
                .filter(admission -> wardId == null || admission.getWard().getId().equals(wardId))
                .sorted(Comparator.comparing(NurseBoardService::bedOrder))
                .map(admission -> toPatient(admission, date, shift, duty, week))
                .toList();
        Set<Long> onWard = patients.stream().flatMap(patient -> patient.onDuty().stream())
                .map(NurseBoardResponse.DutyNurse::nurseProfileId).collect(Collectors.toSet());
        List<NurseWorkload> nurses = workload(admissions, duty, date, shift, nurse -> onWard.contains(nurse.getId())
                || duty.calendar().dayOf(nurse, date).filter(day -> shift.equals(day.shift()))
                .filter(day -> wardId == null || day.ward().getId().equals(wardId)).isPresent());
        return new NurseBoardResponse(date, shift, nurses, patients);
    }

    private NurseBoardResponse.BoardPatient toPatient(Admission admission, LocalDate date, String shift, NurseDuty duty, List<LocalDate> week) {
        return new NurseBoardResponse.BoardPatient(admission.getId(), admission.getAdmissionNo(), PersonNames.of(admission.getPatient()),
                admission.getPatient().getPatientNo(), BedLocation.of(admission.getBed()),
                duty.on(admission.getId(), date, shift).stream()
                        .map(nurse -> new NurseBoardResponse.DutyNurse(nurse.nurse().getId(), PersonNames.of(nurse.nurse().getEmployee()),
                                nurse.assignment() == null ? null : nurse.assignment().getId(),
                                nurse.cover() == null ? null : nurse.cover().getId(),
                                nurse.coveringFor() == null ? null : PersonNames.of(nurse.coveringFor().getEmployee())))
                        .toList(),
                duty.assignments(admission.getId()).stream()
                        .map(assignment -> new NurseBoardResponse.BoardAssignment(assignment.getId(), assignment.getNurseProfile().getId(),
                                PersonNames.of(assignment.getNurseProfile().getEmployee()), assignment.getShift(), assignment.getStartsOn(),
                                workingDays(assignment.getNurseProfile(), assignment.getShift(), date, duty.calendar()),
                                duty.calendar().isAway(assignment.getNurseProfile(), date),
                                duty.calendar().wardOn(assignment.getNurseProfile(), date)
                                        .filter(ward -> !ward.getId().equals(admission.getWard().getId())).map(Ward::getName).orElse(null)))
                        .toList(),
                week.stream().filter(day -> duty.on(admission.getId(), day, shift).isEmpty()).toList());
    }

    /** The nurses of a ward, or every nurse, in this shift. With an admission: the nurses of its ward, and the tasks that patient has. */
    @Transactional(readOnly = true)
    public NurseCandidatesResponse getCandidates(Long admissionId, Long wardId, LocalDate date, String shift) {
        ShiftValues.require(shift);
        List<Admission> admissions = admissionRepository.findByStatus(AdmissionStatus.ADMITTED);
        NurseDuty duty = dutyService.load(admissions.stream().map(Admission::getId).toList(), date, date);
        Optional<Ward> ward = admissionId != null
                ? admissions.stream().filter(admission -> admission.getId().equals(admissionId)).map(Admission::getWard).findFirst()
                : Optional.ofNullable(wardId).flatMap(wardRepository::findById);
        return new NurseCandidatesResponse(
                admissionId == null ? List.of()
                        : taskLoad.inShift(List.of(admissionId), date, shift).getOrDefault(admissionId, List.of()),
                workload(admissions, duty, date, shift, nurse -> ward.map(of -> duty.calendar().isInWard(nurse, date, of)).orElse(true)));
    }

    private List<NurseWorkload> workload(List<Admission> admissions, NurseDuty duty, LocalDate date, String shift,
                                         Predicate<NurseProfile> wanted) {
        LocalDate today = NursingSchedule.shiftDay(LocalDateTime.now());
        Map<Long, List<StaffAbsence>> absences = absenceRepository.findActiveBetween(today, today.plusDays(LEAVE_SHOWN_DAYS)).stream()
                .collect(Collectors.groupingBy(absence -> absence.getEmployee().getId()));
        Map<Long, List<NurseWorkload.WorkloadTask>> tasks = taskLoad.inShift(admissions.stream().map(Admission::getId).toList(), date, shift);
        Map<Long, List<NurseWorkload.WorkloadPatient>> patients = new HashMap<>();
        admissions.stream().sorted(Comparator.comparing(NurseBoardService::bedOrder)).forEach(admission ->
                duty.on(admission.getId(), date, shift).forEach(nurse -> patients.computeIfAbsent(nurse.nurse().getId(), id -> new ArrayList<>())
                        .add(new NurseWorkload.WorkloadPatient(admission.getId(), PersonNames.of(admission.getPatient()),
                                BedLocation.of(admission.getBed()), nurse.cover() != null))));
        return nurseProfileRepository.findActive().stream().filter(wanted).map(nurse -> {
            Optional<NurseCalendar.WorkDay> day = duty.calendar().dayOf(nurse, date);
            List<NurseWorkload.WorkloadPatient> has = patients.getOrDefault(nurse.getId(), List.of());
            return new NurseWorkload(nurse.getId(), PersonNames.of(nurse.getEmployee()), status(nurse, date, shift, duty.calendar()),
                    day.map(NurseCalendar.WorkDay::shift).orElse(null),
                    day.map(NurseCalendar.WorkDay::ward).map(Ward::getName).orElse(null),
                    workingDays(nurse, shift, date, duty.calendar()), has,
                    has.stream().flatMap(patient -> tasks.getOrDefault(patient.admissionId(), List.of()).stream())
                            .sorted(Comparator.comparing(NurseWorkload.WorkloadTask::dueAt)).toList(),
                    absences.getOrDefault(nurse.getEmployee().getId(), List.of()).stream()
                            .map(absence -> new NurseWorkload.AwayPeriod(absence.getFirstDay(), absence.getLastDay())).toList());
        }).toList();
    }

    private static NurseWorkload.Status status(NurseProfile nurse, LocalDate date, String shift, NurseCalendar calendar) {
        if (calendar.isAway(nurse, date)) {
            return NurseWorkload.Status.AWAY;
        }
        return calendar.dayOf(nurse, date)
                .map(day -> shift.equals(day.shift()) ? NurseWorkload.Status.WORKING : NurseWorkload.Status.NOT_WORKING)
                .orElse(NurseWorkload.Status.NO_SCHEDULE);
    }

    private static List<String> workingDays(NurseProfile nurse, String shift, LocalDate date, NurseCalendar calendar) {
        return calendar.scheduleOn(nurse, date).map(schedule -> Stream.of(DayOfWeek.values())
                .map(day -> day.name().substring(0, 3))
                .filter(day -> schedule.getDays().containsKey(day) && NursingSchedule.covers(shift, schedule.getDays().get(day)))
                .toList()).orElse(null);
    }

    private static String bedOrder(Admission admission) {
        BedLocation location = BedLocation.of(admission.getBed());
        return location == null ? "" : location.ward() + " " + location.room() + " " + location.bed();
    }
}
