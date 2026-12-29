package com.shervin_hms_project.hms.enums;

/** What is compared between a guest and a patient record, and how much a match counts. */
public enum MatchField {
    PATIENT_ID(20),
    FULL_NAME(3),
    BIRTH_DATE(3),
    PHONE(3),
    BLOOD_TYPE(1);

    private final int weight;

    MatchField(int weight) {
        this.weight = weight;
    }

    public int weight() {
        return weight;
    }
}
