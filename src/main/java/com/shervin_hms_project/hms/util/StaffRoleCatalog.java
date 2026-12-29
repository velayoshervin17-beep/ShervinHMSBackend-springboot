package com.shervin_hms_project.hms.util;

public final class StaffRoleCatalog {

    public static final String ADMISSION = "ADMISSION";
    public static final String DOCTOR = "DOCTOR";
    public static final String FRONT_DESK = "FRONT_DESK";
    public static final String NURSE = "NURSE";
    public static final String SUPERVISOR = "SUPERVISOR";
    public static final String SUPER_ADMIN = "SUPER_ADMIN";

    /** A new account has this role, without permissions, until one is chosen. It cannot be chosen itself. */
    public static final String NO_ROLE = "NO_ROLE";

    private StaffRoleCatalog() {
    }
}
