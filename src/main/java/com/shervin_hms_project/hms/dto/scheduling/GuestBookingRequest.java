package com.shervin_hms_project.hms.dto.scheduling;

import com.shervin_hms_project.hms.enums.Sex;
import com.shervin_hms_project.hms.enums.VisitedBefore;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

/** What a guest sends to book without signing in. The backend sets the source and the status. */
public record GuestBookingRequest(
        @NotNull Long doctorProfileId,
        @NotNull LocalDate date,
        @NotNull LocalTime time,
        @NotBlank @Size(max = 100) String firstName,
        @Size(max = 100) String middleName,
        @NotBlank @Size(max = 100) String lastName,
        @NotNull @PastOrPresent LocalDate dateOfBirth,
        @NotNull Sex sex,
        @NotBlank @Pattern(regexp = "[0-9+() -]{7,30}", message = "Enter a valid contact number") String phone,
        @NotBlank @Email @Size(max = 150) String email,
        @Size(max = 255) String address,
        @Pattern(regexp = "(A|B|AB|O)[+-]", message = "Choose a blood type from the list") String bloodType,
        @NotBlank @Size(max = 1000) String reason,
        @Size(max = 1000) String additionalNotes,
        @NotNull VisitedBefore visitedBefore,
        @Size(max = 50) String patientIdProvided
) {
}
