package com.shervin_hms_project.hms.storage;

/** A file as the storage service has it: its real size, the type it was sent with and its first bytes. */
public record StoredObject(long size, String contentType, byte[] start) {
}
