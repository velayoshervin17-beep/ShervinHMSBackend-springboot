package com.shervin_hms_project.hms.service.nursing;

import com.shervin_hms_project.hms.entity.NurseAssignment;
import com.shervin_hms_project.hms.entity.NurseCover;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.util.NursingSchedule;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Who has each patient on a day and shift, for the admissions and days it was loaded for. */
public final class NurseDuty {

    /** cover is null for the assigned nurse. assignment is null when nobody was assigned. */
    public record OnDuty(NurseProfile nurse, NurseAssignment assignment, NurseCover cover) {

        /** The nurse who usually has the patient, when this one stands in. */
        public NurseProfile coveringFor() {
            return cover == null || assignment == null ? null : assignment.getNurseProfile();
        }
    }

    private final NurseCalendar calendar;
    private final Map<Long, List<NurseAssignment>> assignments;
    private final Map<Long, List<NurseCover>> covers;

    NurseDuty(NurseCalendar calendar, List<NurseAssignment> assignments, List<NurseCover> covers) {
        this.calendar = calendar;
        this.assignments = assignments.stream().collect(Collectors.groupingBy(assignment -> assignment.getAdmission().getId()));
        this.covers = covers.stream().collect(Collectors.groupingBy(cover -> cover.getAdmission().getId()));
    }

    public NurseCalendar calendar() {
        return calendar;
    }

    public List<NurseAssignment> assignments(Long admissionId) {
        return assignments.getOrDefault(admissionId, List.of());
    }

    public List<NurseCover> covers(Long admissionId) {
        return covers.getOrDefault(admissionId, List.of());
    }

    public Optional<NurseCover> coverOf(NurseAssignment assignment, LocalDate date, String shift) {
        return covers(assignment.getAdmission().getId()).stream()
                .filter(cover -> cover.getAssignment() != null && cover.getAssignment().getId().equals(assignment.getId()))
                .filter(cover -> cover.getDate().equals(date) && cover.getShift().equals(shift))
                .findFirst();
    }

    /** The assigned nurses who work that shift in the patient's ward, with a cover in place of the nurse they stand in for. */
    public List<OnDuty> on(Long admissionId, LocalDate date, String shift) {
        List<OnDuty> nurses = new ArrayList<>();
        for (NurseAssignment assignment : assignments(admissionId)) {
            if (!isFor(assignment, date, shift)) {
                continue;
            }
            Optional<NurseCover> cover = coverOf(assignment, date, shift).filter(row -> !calendar.isAway(row.getNurseProfile(), date));
            if (cover.isPresent()) {
                nurses.add(new OnDuty(cover.get().getNurseProfile(), assignment, cover.get()));
            } else if (calendar.works(assignment.getNurseProfile(), date, shift)
                    && calendar.isInWard(assignment.getNurseProfile(), date, assignment.getAdmission().getWard())) {
                nurses.add(new OnDuty(assignment.getNurseProfile(), assignment, null));
            }
        }
        for (NurseCover cover : covers(admissionId)) {
            if (cover.getAssignment() == null && cover.getDate().equals(date) && cover.getShift().equals(shift)
                    && !calendar.isAway(cover.getNurseProfile(), date)) {
                nurses.add(new OnDuty(cover.getNurseProfile(), null, cover));
            }
        }
        return nurses;
    }

    public boolean has(NurseProfile nurse, Long admissionId, LocalDate date, String shift) {
        return has(nurse.getId(), admissionId, date, shift);
    }

    public boolean has(Long nurseProfileId, Long admissionId, LocalDate date, String shift) {
        return on(admissionId, date, shift).stream().anyMatch(duty -> duty.nurse().getId().equals(nurseProfileId));
    }

    /** True when the assignment is meant for that shift, whether or not the nurse works that day. */
    public static boolean isFor(NurseAssignment assignment, LocalDate date, String shift) {
        return NursingSchedule.covers(assignment.getShift(), shift)
                && (assignment.getStartsOn() == null || !date.isBefore(assignment.getStartsOn()));
    }
}
