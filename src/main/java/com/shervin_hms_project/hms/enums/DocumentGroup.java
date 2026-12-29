package com.shervin_hms_project.hms.enums;

/** Types that share one permission, one size limit and one set of allowed files. See DocumentAccess for the permissions. */
public enum DocumentGroup {
    PATIENT_PHOTO,
    PATIENT_ID,
    MEDICAL_FILE,
    EMPLOYEE_PHOTO,
    EMPLOYEE_FILE;

    public boolean isPhoto() {
        return this == PATIENT_PHOTO || this == EMPLOYEE_PHOTO;
    }

    /** Files that are listed as documents, can be added several at a time and can get another type. */
    public boolean isFile() {
        return this == MEDICAL_FILE || this == EMPLOYEE_FILE;
    }

    public boolean isForPatient() {
        return this == PATIENT_PHOTO || this == PATIENT_ID || this == MEDICAL_FILE;
    }
}
