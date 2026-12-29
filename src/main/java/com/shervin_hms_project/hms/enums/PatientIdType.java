package com.shervin_hms_project.hms.enums;

import lombok.Getter;

import java.util.Locale;
import java.util.regex.Pattern;

/** The IDs HMS accepts and how the number of each one looks. The form in the app gets this list, so the rules are only here. */
@Getter
public enum PatientIdType {
    // Primary
    NATIONAL_ID("National ID", true, 16, "\\d{16}", "16 digits",
            "The 16-digit card number on the front. Not the 12-digit PhilSys Number."),
    PASSPORT("Passport", true, 9, "[A-Z]\\d{6}|[A-Z]{2}\\d{6,7}|[A-Z]\\d{7}[A-Z]", "7 to 9 letters and digits, like P1234567A",
            "Like P1234567A. Older ones: EB1234567, EB123456 or P123456."),
    DRIVERS_LICENSE("Driver’s license", true, 11, "[A-Z]\\d{10}", "1 letter and 10 digits", "1 letter and 10 digits, like N01-12-345678."),
    UMID("UMID", true, 12, "\\d{12}", "12 digits", "The 12-digit CRN."),
    PRC("PRC ID", true, 7, "\\d{7}", "7 digits", "The 7-digit registration number."),

    // Secondary
    SSS("SSS ID", false, 10, "\\d{10}", "10 digits", "10 digits, like 34-1234567-8."),
    PHILHEALTH("PhilHealth ID", false, 12, "\\d{12}", "12 digits", "12 digits, like 12-345678901-2."),
    TIN("TIN ID", false, 12, "\\d{9}|\\d{12}", "9 or 12 digits", "9 digits, or 12 with the branch code."),
    POSTAL("Postal ID"),
    VOTERS("Voter’s ID"),
    SENIOR_CITIZEN("Senior citizen ID"),
    PWD("PWD ID"),
    SEAMANS_BOOK("Seaman’s book"),
    NBI_CLEARANCE("NBI clearance"),
    POLICE_CLEARANCE("Police clearance"),
    BARANGAY("Barangay ID"),
    COMPANY("Company ID"),
    SCHOOL("School ID");

    private final String label;
    /** Only a label on screen. Any type can be the main ID. */
    private final boolean primary;
    private final int maxLength;
    private final String pattern;
    private final String rule;
    private final String hint;

    PatientIdType(String label, boolean primary, int maxLength, String pattern, String rule, String hint) {
        this.label = label;
        this.primary = primary;
        this.maxLength = maxLength;
        this.pattern = pattern;
        this.rule = rule;
        this.hint = hint;
    }

    /** IDs whose number differs from issuer to issuer. */
    PatientIdType(String label) {
        this(label, false, 30, "[A-Z0-9]{3,30}", "3 to 30 letters and digits", "Letters and digits as printed on the ID.");
    }

    /** The form in which numbers are checked, compared and saved. */
    public static String normalize(String number) {
        return number.replaceAll("[\\s\\p{Pd}]", "").toUpperCase(Locale.ROOT);
    }

    public boolean accepts(String normalizedNumber) {
        return Pattern.matches(pattern, normalizedNumber);
    }
}
