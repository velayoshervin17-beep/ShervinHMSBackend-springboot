package com.shervin_hms_project.hms.controller.staff;

import com.shervin_hms_project.hms.dto.staff.CoverNeed;
import com.shervin_hms_project.hms.dto.staff.DeclineLeaveRequest;
import com.shervin_hms_project.hms.dto.staff.DoctorAbsence;
import com.shervin_hms_project.hms.dto.staff.MyLeaveResponse;
import com.shervin_hms_project.hms.dto.staff.RequestLeaveRequest;
import com.shervin_hms_project.hms.dto.staff.SaveStaffAbsenceRequest;
import com.shervin_hms_project.hms.dto.staff.StaffAbsenceResponse;
import com.shervin_hms_project.hms.service.staff.StaffAbsenceService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** The service also checks whose leave the user may see and change. */
@RestController
@RequiredArgsConstructor
public class StaffAbsenceController {

    private static final String CAN_RECORD_LEAVE = "@rbac.can('STAFF_LEAVE', 'WRITE') or @rbac.can('STAFF_LEAVE', 'MANAGE')";

    private final StaffAbsenceService absenceService;

    @GetMapping("/api/staff-absences")
    @PreAuthorize(CAN_RECORD_LEAVE)
    public List<StaffAbsenceResponse> getAbsences(@RequestParam(defaultValue = "CURRENT") StaffAbsenceService.Show show) {
        return absenceService.getAbsences(show);
    }

    @PostMapping("/api/staff-absences")
    @PreAuthorize(CAN_RECORD_LEAVE)
    public ResponseEntity<StaffAbsenceResponse> create(@Valid @RequestBody SaveStaffAbsenceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(absenceService.create(request));
    }

    @PutMapping("/api/staff-absences/{absenceId}")
    @PreAuthorize(CAN_RECORD_LEAVE)
    public StaffAbsenceResponse update(@PathVariable Long absenceId, @Valid @RequestBody SaveStaffAbsenceRequest request) {
        return absenceService.update(absenceId, request);
    }

    @PostMapping("/api/staff-absences/{absenceId}/cancel")
    @PreAuthorize(CAN_RECORD_LEAVE)
    public StaffAbsenceResponse cancel(@PathVariable Long absenceId) {
        return absenceService.cancel(absenceId);
    }

    @PostMapping("/api/staff-absences/{absenceId}/approve")
    @PreAuthorize("@rbac.can('STAFF_LEAVE', 'MANAGE')")
    public StaffAbsenceResponse approve(@PathVariable Long absenceId) {
        return absenceService.approve(absenceId);
    }

    @PostMapping("/api/staff-absences/{absenceId}/decline")
    @PreAuthorize("@rbac.can('STAFF_LEAVE', 'MANAGE')")
    public StaffAbsenceResponse decline(@PathVariable Long absenceId, @Valid @RequestBody DeclineLeaveRequest request) {
        return absenceService.decline(absenceId, request);
    }

    @GetMapping("/api/staff-absences/mine")
    @PreAuthorize("@rbac.can('STAFF_LEAVE', 'VIEW')")
    public List<MyLeaveResponse> getMine() {
        return absenceService.getMine();
    }

    @PostMapping("/api/staff-absences/mine")
    @PreAuthorize("@rbac.can('STAFF_LEAVE', 'VIEW')")
    public ResponseEntity<MyLeaveResponse> requestMine(@Valid @RequestBody RequestLeaveRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(absenceService.requestMine(request));
    }

    @PostMapping("/api/staff-absences/mine/{absenceId}/cancel")
    @PreAuthorize("@rbac.can('STAFF_LEAVE', 'VIEW')")
    public MyLeaveResponse cancelMine(@PathVariable Long absenceId) {
        return absenceService.cancelMine(absenceId);
    }

    @GetMapping("/api/staff-absences/{absenceId}/cover-needs")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'WRITE')")
    public List<CoverNeed> getCoverNeeds(@PathVariable Long absenceId) {
        return absenceService.getCoverNeeds(absenceId);
    }

    @GetMapping("/api/doctors/absences")
    @PreAuthorize("@rbac.can('APPOINTMENTS', 'VIEW')")
    public List<DoctorAbsence> getDoctorAbsences() {
        return absenceService.getDoctorAbsences();
    }
}
