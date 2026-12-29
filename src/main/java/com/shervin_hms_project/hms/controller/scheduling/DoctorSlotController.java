package com.shervin_hms_project.hms.controller.scheduling;

import com.shervin_hms_project.hms.dto.scheduling.AvailableSlotResponse;
import com.shervin_hms_project.hms.service.scheduling.AppointmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
public class DoctorSlotController {

    private final AppointmentService appointmentService;

    @GetMapping("/{doctorProfileId}/slots")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'VIEW')")
    public List<AvailableSlotResponse> getAvailableSlots(
            @PathVariable Long doctorProfileId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointmentService.getAvailableSlots(doctorProfileId, date);
    }
}
