package com.shervin_hms_project.hms.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Where photos and documents are kept, and how large they may be. The limits are the same as those of the buckets. */
@ConfigurationProperties("app.storage")
public record StorageProperties(
        String url,
        String secretKey,
        String avatarBucket,
        String documentBucket,
        long maxPhotoBytes,
        long maxDocumentBytes,
        int downloadLinkMinutes
) {

    public boolean isComplete() {
        return url != null && !url.isBlank() && secretKey != null && !secretKey.isBlank();
    }

    /** Leaves out the key, so it cannot reach a log. */
    @Override
    public String toString() {
        return "StorageProperties[complete=" + isComplete() + "]";
    }
}
