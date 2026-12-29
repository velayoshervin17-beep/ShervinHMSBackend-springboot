package com.shervin_hms_project.hms.dto.inpatient;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/** What a nurse wrote down during the shift, entered at once. */
public record RecordNursingTasksRequest(@NotEmpty @Size(max = 200) List<@NotNull @Valid Entry> entries) {

    public record Entry(
            @NotNull Long taskId,
            @NotNull LocalDateTime dueAt,
            @NotNull Boolean done,
            LocalDateTime performedAt,
            @Size(max = 4000) String notes,
            Long nurseProfileId,
            Boolean byMe
    ) {

        public RecordNursingTaskRequest toRecord() {
            return new RecordNursingTaskRequest(dueAt, done, performedAt, notes, nurseProfileId, byMe);
        }
    }
}
