package com.shervin_hms_project.hms.util;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Writes names and phone numbers in one form, so they can be compared.
 * patients.match_name and patients.match_phone (V26) hold the same forms. Change both together.
 */
public final class MatchKeys {

    private MatchKeys() {
    }

    /** "  Peña  Cruz " becomes "pena cruz". Null when there is nothing to compare. */
    public static String text(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .strip()
                .replaceAll("\\s+", " ");
    }

    /** "+63 917-555 0101" and "0917 555 0101" both become "9175550101". Null when there is nothing to compare. */
    public static String phone(String value) {
        String digits = value == null ? "" : value.replaceAll("[^0-9]", "").replaceFirst("^(00)?(63)?0?", "");
        return digits.isEmpty() ? null : digits;
    }
}
