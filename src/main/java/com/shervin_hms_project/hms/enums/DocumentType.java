package com.shervin_hms_project.hms.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DocumentType {
    PATIENT_PHOTO(DocumentGroup.PATIENT_PHOTO),
    PATIENT_ID(DocumentGroup.PATIENT_ID),

    LAB_RESULT(DocumentGroup.MEDICAL_FILE),
    IMAGING(DocumentGroup.MEDICAL_FILE),
    CONSENT_FORM(DocumentGroup.MEDICAL_FILE),
    REFERRAL_LETTER(DocumentGroup.MEDICAL_FILE),
    INSURANCE_FORM(DocumentGroup.MEDICAL_FILE),
    MEDICAL_OTHER(DocumentGroup.MEDICAL_FILE),

    EMPLOYEE_PHOTO(DocumentGroup.EMPLOYEE_PHOTO),

    LICENSE(DocumentGroup.EMPLOYEE_FILE),
    CONTRACT(DocumentGroup.EMPLOYEE_FILE),
    CERTIFICATE(DocumentGroup.EMPLOYEE_FILE),
    EMPLOYEE_OTHER(DocumentGroup.EMPLOYEE_FILE);

    private final DocumentGroup group;
}
