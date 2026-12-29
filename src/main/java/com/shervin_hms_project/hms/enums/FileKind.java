package com.shervin_hms_project.hms.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/** The files HMS accepts, and how each one starts. The first bytes show what a file really is, whatever its name says. */
@Getter
@RequiredArgsConstructor
public enum FileKind {
    JPEG("image/jpeg", ".jpg") {
        @Override
        public boolean matches(byte[] start) {
            return startsWith(start, 0, (byte) 0xFF, (byte) 0xD8, (byte) 0xFF);
        }
    },
    PNG("image/png", ".png") {
        @Override
        public boolean matches(byte[] start) {
            return startsWith(start, 0, (byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G', (byte) 13, (byte) 10, (byte) 26, (byte) 10);
        }
    },
    WEBP("image/webp", ".webp") {
        @Override
        public boolean matches(byte[] start) {
            return startsWith(start, 0, ascii("RIFF")) && startsWith(start, 8, ascii("WEBP"));
        }
    },
    PDF("application/pdf", ".pdf") {
        @Override
        public boolean matches(byte[] start) {
            return startsWith(start, 0, ascii("%PDF-"));
        }
    };

    /** How many bytes matches() needs. */
    public static final int START_LENGTH = 16;

    private final String contentType;
    private final String extension;

    public abstract boolean matches(byte[] start);

    public boolean isImage() {
        return this != PDF;
    }

    public static Optional<FileKind> of(String contentType) {
        return Arrays.stream(values()).filter(kind -> kind.contentType.equalsIgnoreCase(contentType)).findFirst();
    }

    private static byte[] ascii(String text) {
        return text.getBytes(StandardCharsets.US_ASCII);
    }

    private static boolean startsWith(byte[] bytes, int from, byte... expected) {
        return bytes.length >= from + expected.length
                && Arrays.equals(bytes, from, from + expected.length, expected, 0, expected.length);
    }
}
