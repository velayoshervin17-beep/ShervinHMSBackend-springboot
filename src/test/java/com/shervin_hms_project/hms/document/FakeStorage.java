package com.shervin_hms_project.hms.document;

import com.shervin_hms_project.hms.storage.StorageService;
import com.shervin_hms_project.hms.storage.StoredObject;
import com.shervin_hms_project.hms.storage.UploadLink;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Files in memory, so no test reaches the real storage service. */
class FakeStorage implements StorageService {

    static final byte[] PDF = "%PDF-1.7 test file".getBytes(StandardCharsets.US_ASCII);
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
    static final byte[] WEBP = "RIFF0000WEBPVP8 00".getBytes(StandardCharsets.US_ASCII);

    final Map<String, StoredObject> files = new LinkedHashMap<>();
    final List<String> deleted = new ArrayList<>();
    boolean ready = true;

    @Override
    public boolean isReady() {
        return ready;
    }

    @Override
    public UploadLink createUploadLink(String bucket, String path, String contentType) {
        return new UploadLink("https://storage.test/" + bucket + "/" + path, "PUT", Map.of("Content-Type", contentType));
    }

    @Override
    public Optional<StoredObject> find(String bucket, String path) {
        return Optional.ofNullable(files.get(bucket + "/" + path));
    }

    @Override
    public String createDownloadLink(String bucket, String path, Duration life, String downloadName) {
        return "https://storage.test/signed/" + bucket + "/" + path + (downloadName == null ? "" : "?download=" + downloadName);
    }

    @Override
    public String publicUrl(String bucket, String path) {
        return "https://storage.test/public/" + bucket + "/" + path;
    }

    @Override
    public void delete(String bucket, List<String> paths) {
        paths.forEach(path -> {
            files.remove(bucket + "/" + path);
            deleted.add(bucket + "/" + path);
        });
    }

    /** What the browser does with an upload link. */
    void send(String url, String contentType, byte[] content) {
        send(url, contentType, content, content.length);
    }

    void send(String url, String contentType, byte[] content, long size) {
        files.put(url.substring("https://storage.test/".length()), new StoredObject(size, contentType, content));
    }

    @TestConfiguration
    static class Config {

        @Bean
        @Primary
        FakeStorage fakeStorage() {
            return new FakeStorage();
        }
    }
}
