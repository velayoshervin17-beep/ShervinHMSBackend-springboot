package com.shervin_hms_project.hms.dto.scheduling;

import com.shervin_hms_project.hms.enums.AppointmentSource;
import com.shervin_hms_project.hms.enums.AppointmentStatus;
import com.shervin_hms_project.hms.enums.AppointmentType;
import com.shervin_hms_project.hms.enums.CancellationReason;
import com.shervin_hms_project.hms.enums.Sex;
import com.shervin_hms_project.hms.enums.VisitedBefore;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** An online booking keeps its guest details after staff link it to a patient record. */
public record AppointmentResponse(
        Long id,
        String appointmentNo,
        Long patientId,
        String patientNo,
        String patientName,
        String patientPhone,
        String guestName,
        String guestFirstName,
        String guestMiddleName,
        String guestLastName,
        String guestPhone,
        String guestEmail,
        LocalDate guestBirthDate,
        Sex guestSex,
        String guestAddress,
        String guestBloodType,
        VisitedBefore guestVisitedBefore,
        String guestPatientIdProvided,
        Long doctorProfileId,
        String doctor,
        String department,
        LocalDate date,
        LocalTime time,
        AppointmentType type,
        String reason,
        String additionalNotes,
        AppointmentStatus status,
        int rescheduleCount,
        AppointmentSource source,
        CancellationReason cancellationReason,
        String cancellationNote,
        LocalDateTime cancelledAt,
        String cancelledBy,
        /** The patient is still expected, but the doctor is on leave that day. */
        boolean doctorAway
) {
}
