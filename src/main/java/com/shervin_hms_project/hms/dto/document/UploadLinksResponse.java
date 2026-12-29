package com.shervin_hms_project.hms.dto.document;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** One link per file, in the order of the request. Send each file to its url with this method and these headers. */
public record UploadLinksResponse(UUID batchId, Instant expiresAt, List<FileLink> files) {

    public record FileLink(UUID documentId, String url, String method, Map<String, String> headers) {
    }
}
