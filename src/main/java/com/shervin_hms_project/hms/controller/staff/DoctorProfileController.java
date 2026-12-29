package com.shervin_hms_project.hms.controller.staff;

import com.shervin_hms_project.hms.dto.staff.CreateDoctorProfileRequest;
import com.shervin_hms_project.hms.dto.staff.DoctorProfileResponse;
import com.shervin_hms_project.hms.service.staff.StaffProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
public class DoctorProfileController {

    private final StaffProfileService staffProfileService;

    @PostMapping("/{employeeId}/profile")
    @PreAuthorize("@rbac.can('EMPLOYEES', 'WRITE')")
    public ResponseEntity<DoctorProfileResponse> createDoctorProfile(
            @PathVariable Long employeeId,
            @Valid @RequestBody CreateDoctorProfileRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(staffProfileService.createDoctorProfile(employeeId, request));
    }

    @PutMapping("/{employeeId}/profile")
    @PreAuthorize("@rbac.can('EMPLOYEES', 'WRITE')")
    public DoctorProfileResponse updateDoctorProfile(
            @PathVariable Long employeeId,
            @Valid @RequestBody CreateDoctorProfileRequest request) {
        return staffProfileService.updateDoctorProfile(employeeId, request);
    }
}
