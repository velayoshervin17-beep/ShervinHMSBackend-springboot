package com.shervin_hms_project.hms.dto.admission;

import jakarta.validation.constraints.NotNull;

public record ReserveBedRequest(@NotNull Long bedId) {
}
