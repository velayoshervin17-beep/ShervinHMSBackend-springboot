package com.shervin_hms_project.hms.dto.nursing;

import com.shervin_hms_project.hms.dto.admission.BedLocation;

import java.time.LocalDate;
import java.util.List;

/** The patients of a ward and who has them in one shift of one day. */
public record NurseBoardResponse(LocalDate date, String shift, List<NurseWorkload> nurses, List<BoardPatient> patients) {

    /** daysWithoutNurse: the days of that week, from today, on which nobody has the patient in this shift. */
    public record BoardPatient(Long admissionId, String admissionNo, String patient, String patientNo, BedLocation location,
                               List<DutyNurse> onDuty, List<BoardAssignment> assignments, List<LocalDate> daysWithoutNurse) {
    }

    /** coverId is null for the assigned nurse. coveringFor is null when nobody was assigned. */
    public record DutyNurse(Long nurseProfileId, String nurse, Long assignmentId, Long coverId, String coveringFor) {
    }

    /** days: the weekdays on which the assignment counts, or null when the nurse has no schedule and it counts every day.
     * otherWard: the ward the nurse belongs to that day when it is not the patient's, so the assignment does not count. */
    public record BoardAssignment(Long id, Long nurseProfileId, String nurse, String shift, LocalDate startsOn,
                                  List<String> days, boolean away, String otherWard) {
    }
}
