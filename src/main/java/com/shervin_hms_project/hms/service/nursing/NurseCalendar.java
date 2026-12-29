package com.shervin_hms_project.hms.service.nursing;

import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.NurseSchedule;
import com.shervin_hms_project.hms.entity.NurseScheduleChange;
import com.shervin_hms_project.hms.entity.StaffAbsence;
import com.shervin_hms_project.hms.entity.Ward;
import com.shervin_hms_project.hms.util.NursingSchedule;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** When nurses work, for the days it was loaded for: the weekly schedule, single changed days, and leave. */
public final class NurseCalendar {

    private record NurseDay(Long nurseProfileId, LocalDate date) {
    }

    /** The shift of one day. shift and ward are null on a day off. */
    public record WorkDay(String shift, Ward ward, boolean changed) {
    }

    private final Map<Long, List<NurseSchedule>> schedules;
    private final Map<NurseDay, NurseScheduleChange> changes;
    private final Map<Long, List<StaffAbsence>> absences;

    NurseCalendar(List<NurseSchedule> schedules, List<NurseScheduleChange> changes, List<StaffAbsence> absences) {
        this.schedules = schedules.stream().collect(Collectors.groupingBy(schedule -> schedule.getNurseProfile().getId()));
        this.changes = changes.stream().collect(Collectors.toMap(
                change -> new NurseDay(change.getNurseProfile().getId(), change.getDate()), change -> change));
        this.absences = absences.stream().collect(Collectors.groupingBy(absence -> absence.getEmployee().getId()));
    }

    public Optional<NurseSchedule> scheduleOn(NurseProfile nurse, LocalDate date) {
        return schedules.getOrDefault(nurse.getId(), List.of()).stream()
                .filter(schedule -> !date.isBefore(schedule.getStartsOn())
                        && (schedule.getEndsOn() == null || !date.isAfter(schedule.getEndsOn())))
                .findFirst();
    }

    /** Empty when the nurse has no schedule for that day. Leave is not looked at. */
    public Optional<WorkDay> dayOf(NurseProfile nurse, LocalDate date) {
        NurseScheduleChange change = changes.get(new NurseDay(nurse.getId(), date));
        if (change != null) {
            return Optional.of(new WorkDay(change.getShift(), change.getWard(), true));
        }
        return scheduleOn(nurse, date).map(schedule -> {
            String shift = schedule.getDays().get(NursingSchedule.dayName(date));
            return new WorkDay(shift, shift == null ? null : schedule.getWard(), false);
        });
    }

    public Optional<StaffAbsence> absenceOn(NurseProfile nurse, LocalDate date) {
        return absences.getOrDefault(nurse.getEmployee().getId(), List.of()).stream()
                .filter(absence -> absence.includes(date)).findFirst();
    }

    public boolean isAway(NurseProfile nurse, LocalDate date) {
        return absenceOn(nurse, date).isPresent();
    }

    /** True when the nurse would work this shift if they were not on leave. A nurse without a schedule can work any shift. */
    public boolean isScheduled(NurseProfile nurse, LocalDate date, String shift) {
        return dayOf(nurse, date).map(day -> shift.equals(day.shift())).orElse(true);
    }

    /** The ward the nurse belongs to that day: the one they are lent to, or their own. Empty without a schedule. */
    public Optional<Ward> wardOn(NurseProfile nurse, LocalDate date) {
        return dayOf(nurse, date).map(WorkDay::ward).or(() -> scheduleOn(nurse, date).map(NurseSchedule::getWard));
    }

    /** A nurse without a schedule is not tied to a ward yet. */
    public boolean isInWard(NurseProfile nurse, LocalDate date, Ward ward) {
        return wardOn(nurse, date).map(own -> own.getId().equals(ward.getId())).orElse(true);
    }

    public boolean works(NurseProfile nurse, LocalDate date, String shift) {
        return isScheduled(nurse, date, shift) && !isAway(nurse, date);
    }
}
