package com.shervin_hms_project.hms.service.scheduling;

import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentCount;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentFilter;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentResponse;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentRescheduleResponse;
import com.shervin_hms_project.hms.dto.scheduling.RescheduleAppointmentRequest;
import com.shervin_hms_project.hms.dto.scheduling.AvailableSlotResponse;
import com.shervin_hms_project.hms.dto.scheduling.BookAppointmentRequest;
import com.shervin_hms_project.hms.dto.scheduling.EditAppointmentRequest;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingRequest;
import com.shervin_hms_project.hms.dto.scheduling.UpdateAppointmentStatusRequest;
import com.shervin_hms_project.hms.entity.Appointment;
import com.shervin_hms_project.hms.entity.DoctorProfile;

import java.time.LocalDate;
import java.util.List;

public interface AppointmentService {

    AppointmentResponse bookAppointment(BookAppointmentRequest request);

    /** Books for a guest without a signed-in user. The caller has locked the doctor and checked that the time is free. */
    Appointment bookGuest(DoctorProfile doctor, GuestBookingRequest request, int durationMinutes);

    /** The latest day first, or the earliest day first when ascending. Within a day always by time. */
    PageResponse<AppointmentResponse> search(AppointmentFilter filter, boolean ascending, int page, int size);

    /** Totals per day, department and status. doctorProfileId and department may be null. */
    List<AppointmentCount> countByDay(LocalDate from, LocalDate to, Long doctorProfileId, String department);

    AppointmentResponse get(Long appointmentId);

    /** Connects a guest's booking to a patient record that staff chose. The guest details stay as they were given. */
    AppointmentResponse linkPatient(Long appointmentId, Long patientId);

    AppointmentResponse changeStatus(Long appointmentId, UpdateAppointmentStatusRequest request);

    /** For a doctor who may only view appointments: ends the visit of their own checked-in patient. */
    AppointmentResponse completeOwnVisit(Long appointmentId);

    /** Corrects the visit type, reason and notes, until the patient is checked in. */
    AppointmentResponse edit(Long appointmentId, EditAppointmentRequest request);

    /**
     * Other appointments the same person has that day, to warn staff before they book, move or confirm one.
     * Name the patient, or the appointment. A guest is the same person when the name and birth date are the same.
     */
    List<AppointmentResponse> findSameDay(LocalDate date, Long patientId, Long appointmentId);

    /** Moves the appointment and keeps its number. The time it had is free again, and the move is kept in its history. */
    AppointmentResponse reschedule(Long appointmentId, RescheduleAppointmentRequest request);

    List<AppointmentRescheduleResponse> getReschedules(Long appointmentId);

    List<AvailableSlotResponse> getAvailableSlots(Long doctorProfileId, LocalDate date);
}
