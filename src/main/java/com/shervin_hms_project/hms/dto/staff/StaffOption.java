package com.shervin_hms_project.hms.dto.staff;

import java.util.List;

/** One entry in a doctor or nurse picker. id is the profile ID. days is the weekly clinic schedule (doctors only). */
public record StaffOption(Long id, String name, Long departmentId, String department, String detail, List<String> days) {
    public StaffOption(Long id, String name, Long departmentId, String department, String detail) {
        this(id, name, departmentId, department, detail, List.of());
    }
}
