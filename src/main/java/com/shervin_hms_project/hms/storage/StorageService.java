package com.shervin_hms_project.hms.storage;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/** Keeps the files. The browser sends and reads them with short-lived links, so no file passes through this server. */
public interface StorageService {

    /** How long an upload link works. The storage service decides this. */
    Duration UPLOAD_LINK_LIFE = Duration.ofHours(2);

    /** False when the storage settings are missing. Every other call then fails with a clear message. */
    boolean isReady();

    UploadLink createUploadLink(String bucket, String path, String contentType);

    /** Empty when no file has arrived at this path. */
    Optional<StoredObject> find(String bucket, String path);

    /** With a download name the browser saves the file under that name. Without one it opens the file. */
    String createDownloadLink(String bucket, String path, Duration life, String downloadName);

    /** The permanent address of a file in a public bucket. */
    String publicUrl(String bucket, String path);

    void delete(String bucket, List<String> paths);
}
