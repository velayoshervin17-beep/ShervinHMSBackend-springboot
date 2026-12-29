package com.shervin_hms_project.hms.dto.ward;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** wardId is used when the room is created. A room stays in its ward. */
public record SaveRoomRequest(
        @NotNull Long wardId,
        @NotBlank @Size(max = 20) String number,
        @Size(max = 50) String type,
        Boolean active
) {
}
