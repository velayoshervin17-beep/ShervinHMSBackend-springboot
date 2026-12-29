package com.shervin_hms_project.hms.util;

public final class TextValues {

    private TextValues() {
    }

    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
