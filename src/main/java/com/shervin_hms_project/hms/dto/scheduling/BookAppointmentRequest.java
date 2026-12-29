package com.shervin_hms_project.hms.dto.scheduling;

import com.shervin_hms_project.hms.enums.AppointmentSource;
import com.shervin_hms_project.hms.enums.AppointmentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

/** A booking by staff, always for a registered patient. Guests book for themselves, see GuestBookingRequest. */
public record BookAppointmentRequest(
        @NotNull Long patientId,
        @Null(message = NO_GUESTS) String guestName,
        @Null(message = NO_GUESTS) String guestPhone,
        @Null(message = NO_GUESTS) String guestEmail,
        @NotNull Long doctorProfileId,
        @NotNull LocalDate date,
        @NotNull LocalTime time,
        @NotNull AppointmentType type,
        @NotBlank(message = "Enter the reason for the visit") @Size(max = 1000) String reason,
        @NotNull AppointmentSource source
) {
    private static final String NO_GUESTS = "Staff book for registered patients only";
}
