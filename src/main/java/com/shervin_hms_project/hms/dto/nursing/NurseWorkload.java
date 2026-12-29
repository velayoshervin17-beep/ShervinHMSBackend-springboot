package com.shervin_hms_project.hms.dto.nursing;

import com.shervin_hms_project.hms.dto.admission.BedLocation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** What a nurse has in one shift of one day, so the supervisor can judge if they can take another patient. */
public record NurseWorkload(
        Long nurseProfileId,
        String name,
        Status status,
        /** The shift and ward of the nurse that day, which can differ from the shift asked for. */
        String worksShift,
        String ward,
        /** The weekdays on which the nurse works the shift asked for, or null without a schedule. */
        List<String> days,
        List<WorkloadPatient> patients,
        List<WorkloadTask> tasks,
        /** Leave now or in the next 30 days. */
        List<AwayPeriod> away
) {

    public enum Status {
        WORKING,
        NOT_WORKING,
        AWAY,
        NO_SCHEDULE
    }

    public record WorkloadPatient(Long admissionId, String patient, BedLocation location, boolean cover) {
    }

    /** overdue: due before now and not recorded. */
    public record WorkloadTask(Long admissionId, String patient, String task, LocalDateTime dueAt, boolean overdue) {
    }

    public record AwayPeriod(LocalDate firstDay, LocalDate lastDay) {
    }
}
