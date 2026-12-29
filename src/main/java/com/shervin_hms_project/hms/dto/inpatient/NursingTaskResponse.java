package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.dto.admission.BedLocation;
import com.shervin_hms_project.hms.enums.NursingTaskPriority;
import com.shervin_hms_project.hms.enums.NursingTaskStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * times are the due times nobody recorded yet: all that passed, and the next one when it is in the shift on now. A closed
 * task can still have some. dueAt is the oldest of them, or else the next time it is due. shift is the shift that has to do it, and nurses are the people who
 * have the patient in that shift, with covers in place of nurses who are away. Both are empty when nothing is left to do. assignedNurses are the nurses of the patient on every
 * shift, with those whose assignment ended in the last day, because any of them can have done a task that is entered now. lastRecord is null until it is done for the first time.
 */
public record NursingTaskResponse(
        Long id,
        Long admissionId,
        Long patientId,
        String patientName,
        BedLocation location,
        Long treatmentPlanItemId,
        String task,
        LocalDateTime dueAt,
        List<LocalDateTime> times,
        String frequency,
        boolean repeats,
        LocalDate endsOn,
        NursingTaskPriority priority,
        NursingTaskStatus status,
        String statusReason,
        boolean overdue,
        String shift,
        List<String> nurses,
        List<AssignedNurse> assignedNurses,
        String notes,
        NursingTaskRecordResponse lastRecord
) {

    public record AssignedNurse(Long nurseProfileId, String name) {
    }
}
