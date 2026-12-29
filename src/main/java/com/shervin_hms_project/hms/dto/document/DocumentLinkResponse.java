package com.shervin_hms_project.hms.dto.document;

import java.time.Instant;

/** A link that opens one file and stops working after a few minutes. Both are null when there is no photo. */
public record DocumentLinkResponse(String url, Instant expiresAt) {
}
