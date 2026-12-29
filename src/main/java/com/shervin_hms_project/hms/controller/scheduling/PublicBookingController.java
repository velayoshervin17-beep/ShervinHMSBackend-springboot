package com.shervin_hms_project.hms.controller.scheduling;

import com.shervin_hms_project.hms.dto.scheduling.GuestBookingOptions.Confirmation;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingOptions.Days;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingOptions.DepartmentOption;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingOptions.DoctorOption;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingOptions.Slot;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingRequest;
import com.shervin_hms_project.hms.service.scheduling.GuestBookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Booking for guests. Everyone can call these endpoints without signing in (see SecurityConfig). */
@RestController
@RequestMapping("/api/public/booking")
@RequiredArgsConstructor
public class PublicBookingController {

    private final GuestBookingService guestBookingService;

    @GetMapping("/departments")
    public List<DepartmentOption> getDepartments() {
        return guestBookingService.getDepartments();
    }

    @GetMapping("/departments/{departmentId}/doctors")
    public List<DoctorOption> getDoctors(@PathVariable Long departmentId) {
        return guestBookingService.getDoctors(departmentId);
    }

    /** Without a doctorId, for any doctor of the department. The month is written as 2026-12. */
    @GetMapping("/departments/{departmentId}/days")
    public Days getDays(
            @PathVariable Long departmentId,
            @RequestParam(required = false) Long doctorId,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return guestBookingService.getDays(departmentId, doctorId, month);
    }

    @GetMapping("/departments/{departmentId}/slots")
    public List<Slot> getSlots(
            @PathVariable Long departmentId,
            @RequestParam(required = false) Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return guestBookingService.getSlots(departmentId, doctorId, date);
    }

    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public Confirmation book(@Valid @RequestBody GuestBookingRequest request) {
        return guestBookingService.book(request);
    }
}
