package com.shervin_hms_project.hms.dto.scheduling;

import com.shervin_hms_project.hms.enums.AppointmentStatus;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** What the public booking pages show. Nothing here identifies a patient or another guest. */
public final class GuestBookingOptions {

    public record DepartmentOption(Long id, String name, long doctors) {
    }

    /** days: the weekdays on which the doctor has a clinic that guests can book. */
    public record DoctorOption(Long id, String name, String specialty, String department, List<String> days) {
    }

    /** A day with a clinic. open is false when every time is taken. */
    public record Day(LocalDate date, boolean open) {
    }

    /** lastDate is the last day that can be booked now. */
    public record Days(LocalDate lastDate, List<Day> days) {
    }

    /** A free time. When any doctor will do, doctorProfileId is the doctor who gets the visit. */
    public record Slot(LocalTime time, int minutes, Long doctorProfileId, String doctor) {
    }

    public record Confirmation(
            String appointmentNo, String doctor, String department, LocalDate date, LocalTime time, AppointmentStatus status) {
    }

    private GuestBookingOptions() {
    }
}
