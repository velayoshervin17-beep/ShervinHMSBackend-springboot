package com.shervin_hms_project.hms.document;

import com.shervin_hms_project.hms.enums.PatientIdType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PatientIdRulesTest {

    @ParameterizedTest
    @CsvSource({
            "NATIONAL_ID, 1234-5678-9012-3407, true", "NATIONAL_ID, 123456789012, false", "NATIONAL_ID, 12345678901234567, false",
            "PASSPORT, P123456, true", "PASSPORT, eb 123456, true", "PASSPORT, EB1234567, true", "PASSPORT, P1234567A, true",
            "PASSPORT, P1234567, false", "PASSPORT, 1234567, false",
            "DRIVERS_LICENSE, N01-12-345678, true", "DRIVERS_LICENSE, N01-12-34567, false", "DRIVERS_LICENSE, 01123456789, false",
            "UMID, 1234-5678901-2, true", "UMID, 12345678901, false",
            "PRC, 1234567, true", "PRC, 123456, false",
            "SSS, 34-1234567-8, true", "SSS, 341234567, false",
            "PHILHEALTH, 12-345678901-2, true", "PHILHEALTH, 1234567890, false",
            "TIN, 123-456-789, true", "TIN, 123-456-789-000, true", "TIN, 1234567890, false",
            "COMPANY, ab1, true", "COMPANY, ab, false", "COMPANY, AB/123, false", "SCHOOL, 2020-00123-MN-0, true",
    })
    void eachTypeHasItsOwnNumberRule(PatientIdType type, String number, boolean accepted) {
        assertEquals(accepted, type.accepts(PatientIdType.normalize(number)), type + " " + number);
    }
}
