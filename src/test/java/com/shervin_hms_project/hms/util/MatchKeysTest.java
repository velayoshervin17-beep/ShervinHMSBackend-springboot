package com.shervin_hms_project.hms.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MatchKeysTest {

    @Test
    void namesIgnoreCaseAccentsAndExtraSpaces() {
        assertEquals("maria pena cruz", MatchKeys.text("  MARÍA  Peña Cruz "));
        assertNull(MatchKeys.text("  "));
        assertNull(MatchKeys.text(null));
    }

    @Test
    void phoneNumbersIgnoreThePrefixAndPunctuation() {
        for (String phone : new String[]{"0917 555 0101", "+63 917-555-0101", "639175550101", "+63 (0)917 555 0101", "9175550101"}) {
            assertEquals("9175550101", MatchKeys.phone(phone), phone);
        }
        assertNull(MatchKeys.phone("n/a"));
        assertNull(MatchKeys.phone(null));
    }
}
