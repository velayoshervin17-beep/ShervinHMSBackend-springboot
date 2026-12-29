package com.shervin_hms_project.hms.dto.nursing;

import java.util.List;

/** Every nurse with their workload in the shift, and the tasks of the patient who needs a nurse. */
public record NurseCandidatesResponse(List<NurseWorkload.WorkloadTask> patientTasks, List<NurseWorkload> nurses) {
}
