package com.shervin_hms_project.hms.audit;

import org.springframework.stereotype.Component;

import java.lang.reflect.Array;
import java.time.temporal.Temporal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Removes sensitive values and caps audit JSON payloads before persistence. */
@Component
public class AuditValueSanitizer {

    private static final String REDACTED = "***REDACTED***";
    private static final int MAX_DEPTH = 4;
    private static final int MAX_ENTRIES = 100;
    private static final int MAX_ITEMS = 100;
    private static final int MAX_STRING = 2000;
    private static final int MAX_KEY = 100;

    private static final Set<String> SENSITIVE_TOKENS = Set.of(
            "password", "passwd", "pwd", "secret", "token", "jwt", "authorization",
            "credential", "apikey", "api_key", "privatekey", "private_key"
    );

    public Map<String, Object> sanitize(Map<String, Object> values) {
        if (values == null || values.isEmpty()) {
            return Map.of();
        }
        return sanitizeMap(values, 1);
    }

    private Map<String, Object> sanitizeMap(Map<?, ?> values, int depth) {
        Map<String, Object> result = new LinkedHashMap<>();
        int count = 0;
        for (Map.Entry<?, ?> entry : values.entrySet()) {
            if (count++ >= MAX_ENTRIES) {
                result.put("_truncated", true);
                break;
            }
            String key = limit(String.valueOf(entry.getKey()), MAX_KEY);
            if (isSensitive(key)) {
                result.put(key, REDACTED);
                continue;
            }
            result.put(key, sanitizeValue(entry.getValue(), depth + 1));
        }
        return result;
    }

    private Object sanitizeValue(Object value, int depth) {
        if (depth > MAX_DEPTH) {
            return "[TRUNCATED]";
        }
        if (value == null) {
            return null;
        }
        if (value instanceof String string) {
            return limit(string, MAX_STRING);
        }
        if (value instanceof Number || value instanceof Boolean || value instanceof Character) {
            return value;
        }
        if (value instanceof Enum<?> enumValue) {
            return enumValue.name();
        }
        if (value instanceof Temporal temporal) {
            return temporal.toString();
        }
        if (value instanceof Map<?, ?> map) {
            return sanitizeMap(map, depth);
        }
        if (value instanceof Iterable<?> iterable) {
            return sanitizeIterable(iterable, depth);
        }
        if (value.getClass().isArray()) {
            List<Object> items = new ArrayList<>();
            int length = Array.getLength(value);
            for (int i = 0; i < length && i < MAX_ITEMS; i++) {
                items.add(sanitizeValue(Array.get(value, i), depth + 1));
            }
            if (length > MAX_ITEMS) {
                items.add("[TRUNCATED]");
            }
            return items;
        }
        return limit(value.toString(), MAX_STRING);
    }

    private List<Object> sanitizeIterable(Iterable<?> iterable, int depth) {
        List<Object> items = new ArrayList<>();
        int count = 0;
        for (Object item : iterable) {
            if (count++ >= MAX_ITEMS) {
                items.add("[TRUNCATED]");
                break;
            }
            items.add(sanitizeValue(item, depth + 1));
        }
        return items;
    }

    private boolean isSensitive(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        String normalized = key.toLowerCase(Locale.ROOT);
        return SENSITIVE_TOKENS.stream().anyMatch(normalized::contains);
    }

    private String limit(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
