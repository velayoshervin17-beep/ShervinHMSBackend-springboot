package com.shervin_hms_project.hms.dto.inpatient;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Limits only reject impossible readings; clinical thresholds are set by hospital staff. */
public record RecordVitalSignRequest(
        @NotNull @Min(1) @Max(400) Integer systolic,
        @NotNull @Min(0) @Max(300) Integer diastolic,
        @NotNull @Min(0) @Max(400) Integer heartRate,
        @NotNull @Min(0) @Max(150) Integer respiratoryRate,
        @NotNull @DecimalMin("10.0") @DecimalMax("50.0") @Digits(integer = 2, fraction = 1) BigDecimal temperature,
        @NotNull @Min(0) @Max(100) Integer spo2,
        @Min(0) @Max(10) Integer painScore,
        @DecimalMin("0.1") @Digits(integer = 3, fraction = 2) BigDecimal weightKg,
        @Size(max = 4000) String notes
) {
}
