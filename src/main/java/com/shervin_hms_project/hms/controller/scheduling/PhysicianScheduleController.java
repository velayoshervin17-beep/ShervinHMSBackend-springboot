package com.shervin_hms_project.hms.controller.scheduling;

import com.shervin_hms_project.hms.dto.scheduling.CreatePhysicianScheduleRequest;
import com.shervin_hms_project.hms.dto.scheduling.PhysicianScheduleResponse;
import com.shervin_hms_project.hms.service.scheduling.PhysicianScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/doctors/{doctorProfileId}/schedules")
@RequiredArgsConstructor
public class PhysicianScheduleController {

    private final PhysicianScheduleService physicianScheduleService;

    @PostMapping
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'MANAGE')")
    public ResponseEntity<PhysicianScheduleResponse> createSchedule(
            @PathVariable Long doctorProfileId,
            @Valid @RequestBody CreatePhysicianScheduleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(physicianScheduleService.createSchedule(doctorProfileId, request));
    }

    @PutMapping("/{scheduleId}")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'MANAGE')")
    public PhysicianScheduleResponse updateSchedule(
            @PathVariable Long doctorProfileId,
            @PathVariable Long scheduleId,
            @Valid @RequestBody CreatePhysicianScheduleRequest request) {
        return physicianScheduleService.updateSchedule(doctorProfileId, scheduleId, request);
    }

    @GetMapping
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'VIEW')")
    public List<PhysicianScheduleResponse> getSchedules(@PathVariable Long doctorProfileId) {
        return physicianScheduleService.getSchedules(doctorProfileId);
    }
}
