package com.shervin_hms_project.hms.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class RbacCatalog {

    public static final String ROLE_SUPER_ADMIN = "SUPER_ADMIN";

    /** Read, Write (add and change) and the special action of a module. Write and the special action include Read. */
    public static final List<String> ACTIONS = List.of("VIEW", "WRITE", "MANAGE");

    public record ModuleDef(String code, String label) {}

    public static final List<ModuleDef> MODULES = List.of(
            new ModuleDef("PATIENTS", "Patients"),
            new ModuleDef("PATIENT_IDS", "Patient IDs"),
            new ModuleDef("MEDICAL_RECORDS", "Medical Records"),
            new ModuleDef("APPOINTMENTS", "Appointments"),
            new ModuleDef("OUTPATIENT_VISITS", "Outpatient Visits"),
            new ModuleDef("ADMISSION_REQUESTS", "Admission Requests"),
            new ModuleDef("ADMISSIONS", "Admissions"),
            new ModuleDef("WARDS_BEDS", "Wards & Beds"),
            new ModuleDef("WARD_ROOM_SETUP", "Ward & Room Setup"),
            new ModuleDef("NURSE_ASSIGNMENTS", "Nurse Assignments"),
            new ModuleDef("STAFF_LEAVE", "Staff Leave"),
            new ModuleDef("VITAL_SIGNS", "Vital Signs"),
            new ModuleDef("MEDICATION_ORDERS", "Medication Orders"),
            new ModuleDef("MEDICATION_ADMINISTRATION", "Medication Administration"),
            new ModuleDef("NURSING_TASKS", "Nursing Tasks"),
            new ModuleDef("TREATMENT_PLANS", "Treatment Plans"),
            new ModuleDef("LABS_IMAGING", "Order Labs & Imaging"),
            new ModuleDef("PATIENT_ALERTS", "Patient Alerts"),
            new ModuleDef("DISCHARGES", "Discharges"),
            new ModuleDef("USER_ACCOUNTS", "User Accounts"),
            new ModuleDef("EMPLOYEES", "Employees"),
            new ModuleDef("ROLES_PERMISSIONS", "Roles & Permissions"),
            new ModuleDef("AUDIT_LOGS", "Audit Logs")
    );

    private RbacCatalog() {}

    public static Map<String, Boolean> allActions(boolean value) {
        Map<String, Boolean> actions = new LinkedHashMap<>();
        for (String action : ACTIONS) {
            actions.put(action, value);
        }
        return actions;
    }

    public static Map<String, Map<String, Boolean>> allPermissions(boolean value) {
        Map<String, Map<String, Boolean>> permissions = new LinkedHashMap<>();
        for (ModuleDef module : MODULES) {
            permissions.put(module.code(), allActions(value));
        }
        return permissions;
    }
}
