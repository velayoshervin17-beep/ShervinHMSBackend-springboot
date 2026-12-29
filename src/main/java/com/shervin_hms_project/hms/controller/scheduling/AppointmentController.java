package com.shervin_hms_project.hms.controller.scheduling;

import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentCount;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentFilter;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentHistoryResponse;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentResponse;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentRescheduleResponse;
import com.shervin_hms_project.hms.dto.scheduling.RescheduleAppointmentRequest;
import com.shervin_hms_project.hms.dto.scheduling.BookAppointmentRequest;
import com.shervin_hms_project.hms.dto.scheduling.EditAppointmentRequest;
import com.shervin_hms_project.hms.dto.scheduling.LinkPatientRequest;
import com.shervin_hms_project.hms.dto.scheduling.PatientMatchResponse;
import com.shervin_hms_project.hms.dto.scheduling.UpdateAppointmentStatusRequest;
import com.shervin_hms_project.hms.service.scheduling.AppointmentHistoryService;
import com.shervin_hms_project.hms.service.scheduling.AppointmentService;
import com.shervin_hms_project.hms.service.scheduling.PatientMatchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/appointments")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final AppointmentHistoryService appointmentHistoryService;
    private final PatientMatchService patientMatchService;

    @GetMapping
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'VIEW')")
    public PageResponse<AppointmentResponse> search(
            @ModelAttribute AppointmentFilter filter,
            @RequestParam(defaultValue = "false") boolean ascending,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return appointmentService.search(filter, ascending, page, size);
    }

    /** Totals per day, department and status, for the calendar and the dashboards. */
    @GetMapping("/counts")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'VIEW')")
    public List<AppointmentCount> countByDay(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) String department) {
        return appointmentService.countByDay(from, to, doctorId, department);
    }

    @GetMapping("/{appointmentId}")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'VIEW')")
    public AppointmentResponse get(@PathVariable Long appointmentId) {
        return appointmentService.get(appointmentId);
    }

    @PatchMapping("/{appointmentId}/status")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'WRITE')")
    public AppointmentResponse changeStatus(
            @PathVariable Long appointmentId,
            @Valid @RequestBody UpdateAppointmentStatusRequest request) {
        return appointmentService.changeStatus(appointmentId, request);
    }

    /** A doctor ends their own visit. Viewing is enough, because the service accepts only that doctor. */
    @PostMapping("/{appointmentId}/complete")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'VIEW')")
    public AppointmentResponse completeOwnVisit(@PathVariable Long appointmentId) {
        return appointmentService.completeOwnVisit(appointmentId);
    }

    @PutMapping("/{appointmentId}")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'WRITE')")
    public AppointmentResponse edit(@PathVariable Long appointmentId, @Valid @RequestBody EditAppointmentRequest request) {
        return appointmentService.edit(appointmentId, request);
    }

    /** Other appointments of the same person that day. Give patientId or appointmentId. */
    @GetMapping("/same-day")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'WRITE')")
    public List<AppointmentResponse> findSameDay(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) Long appointmentId) {
        return appointmentService.findSameDay(date, patientId, appointmentId);
    }

    @PostMapping("/{appointmentId}/reschedule")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'WRITE')")
    public AppointmentResponse reschedule(
            @PathVariable Long appointmentId,
            @Valid @RequestBody RescheduleAppointmentRequest request) {
        return appointmentService.reschedule(appointmentId, request);
    }

    /** Every time the appointment was moved, the latest first. */
    @GetMapping("/{appointmentId}/reschedules")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'VIEW')")
    public List<AppointmentRescheduleResponse> getReschedules(@PathVariable Long appointmentId) {
        return appointmentService.getReschedules(appointmentId);
    }

    /** Who booked, confirmed, moved, checked in or closed the appointment, the latest first. */
    @GetMapping("/{appointmentId}/history")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'VIEW')")
    public List<AppointmentHistoryResponse> getHistory(@PathVariable Long appointmentId) {
        return appointmentHistoryService.getHistory(appointmentId);
    }

    /** Patient records that may be the guest who booked. It shows patient details, so it needs both permissions. */
    @GetMapping("/{appointmentId}/patient-matches")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'VIEW') and @rbac.can('PATIENTS', 'VIEW')")
    public List<PatientMatchResponse> getPatientMatches(@PathVariable Long appointmentId) {
        return patientMatchService.findMatches(appointmentId);
    }

    @PostMapping("/{appointmentId}/link-patient")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'WRITE')")
    public AppointmentResponse linkPatient(
            @PathVariable Long appointmentId,
            @Valid @RequestBody LinkPatientRequest request) {
        return appointmentService.linkPatient(appointmentId, request.patientId());
    }

    @PostMapping
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'WRITE')")
    public ResponseEntity<AppointmentResponse> bookAppointment(
            @Valid @RequestBody BookAppointmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(appointmentService.bookAppointment(request));
    }
}
