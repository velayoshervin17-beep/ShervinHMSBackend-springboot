package com.shervin_hms_project.hms.controller.staff;

import com.shervin_hms_project.hms.dto.staff.DepartmentOption;
import com.shervin_hms_project.hms.dto.staff.StaffOption;
import com.shervin_hms_project.hms.dto.ward.WardOption;
import com.shervin_hms_project.hms.service.staff.StaffOptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Lists for doctor, nurse, department and ward pickers: names only, no contact or licence details. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class StaffOptionController {

    private static final String CAN_PICK_DOCTORS = "@rbac.can('ADMISSIONS', 'VIEW') "
            + "or @rbac.can('ADMISSION_REQUESTS', 'VIEW') or @rbac.can('APPOINTMENTS', 'VIEW')";

    private final StaffOptionService staffOptionService;

    @GetMapping("/doctors")
    @PreAuthorize(CAN_PICK_DOCTORS)
    public List<StaffOption> getDoctors() {
        return staffOptionService.getDoctors();
    }

    @GetMapping("/nurses")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'VIEW')")
    public List<StaffOption> getNurses() {
        return staffOptionService.getNurses();
    }

    @GetMapping("/departments")
    @PreAuthorize(CAN_PICK_DOCTORS + " or @rbac.can('EMPLOYEES', 'VIEW')")
    public List<DepartmentOption> getDepartments() {
        return staffOptionService.getDepartments();
    }

    /** Doctors name a ward in an admission request, but may not open the bed board. */
    @GetMapping("/ward-options")
    @PreAuthorize("@rbac.can('ADMISSIONS', 'VIEW') or @rbac.can('ADMISSION_REQUESTS', 'VIEW')")
    public List<WardOption> getWards() {
        return staffOptionService.getWards();
    }
}
