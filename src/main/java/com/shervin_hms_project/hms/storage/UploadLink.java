package com.shervin_hms_project.hms.storage;

import java.util.Map;

/** Where and how the browser sends one file. */
public record UploadLink(String url, String method, Map<String, String> headers) {
}
