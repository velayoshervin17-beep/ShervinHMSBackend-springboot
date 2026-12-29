package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.dto.admission.BedLocation;
import com.shervin_hms_project.hms.enums.NursingTaskPriority;
import com.shervin_hms_project.hms.enums.Sex;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** What a nurse prints before the shift: every due time in the shift, for each of their patients. */
public record NursingShiftListResponse(String nurse, LocalDateTime from, LocalDateTime to, List<ShiftPatient> patients) {

    /**
     * allergies is null when the reader may not open medical records, and empty when none are recorded. earlier holds
     * the times before this shift that nobody recorded yet.
     */
    public record ShiftPatient(
            Long admissionId,
            String patientName,
            String patientNo,
            LocalDate dateOfBirth,
            Sex sex,
            BedLocation location,
            List<String> allergies,
            List<DueTask> tasks,
            List<DueTask> earlier
    ) {
    }

    public record DueTask(Long taskId, String task, LocalDateTime dueAt, NursingTaskPriority priority, String notes) {
    }
}
