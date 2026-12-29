package com.shervin_hms_project.hms.dto.document;

import java.util.List;
import java.util.UUID;

/** What became of each file of an upload. problem is set only for a file that was not saved. */
public record UploadResultResponse(int saved, int total, List<FileResult> files) {

    public record FileResult(UUID documentId, boolean saved, String problem) {
    }
}
