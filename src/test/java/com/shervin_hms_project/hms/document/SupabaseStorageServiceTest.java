package com.shervin_hms_project.hms.document;

import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.storage.StorageProperties;
import com.shervin_hms_project.hms.storage.StoredObject;
import com.shervin_hms_project.hms.storage.SupabaseStorageService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The calls to Supabase, against a small local server that answers as Supabase does. */
class SupabaseStorageServiceTest {

    private final List<String> requests = new ArrayList<>();
    private HttpServer server;
    private SupabaseStorageService storage;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        Map<String, String> answers = Map.of(
                "/storage/v1/object/upload/sign/files/a.pdf", "{\"url\":\"/object/upload/sign/files/a.pdf?token=t\"}",
                "/storage/v1/object/sign/files/a.pdf", "{\"signedURL\":\"/object/sign/files/a.pdf?token=t\"}",
                "/storage/v1/object/info/files/a.pdf", "{\"size\":5000,\"content_type\":\"application/pdf\"}",
                "/storage/v1/object/authenticated/files/a.pdf", "%PDF-1.7 and then the rest of the file",
                "/storage/v1/object/files", "[]");
        server.createContext("/", exchange -> {
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath() + " key=" + exchange.getRequestHeaders().getFirst("apikey")
                    + " range=" + exchange.getRequestHeaders().getFirst("Range") + " " + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String answer = answers.get(exchange.getRequestURI().getPath());
            boolean missing = exchange.getRequestURI().getPath().endsWith("missing.pdf");
            byte[] body = (answer != null ? answer : missing ? "{\"statusCode\":\"404\",\"error\":\"not_found\"}" : "{\"statusCode\":\"403\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(answer != null ? 200 : 400, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        storage = new SupabaseStorageService(properties("http://127.0.0.1:" + server.getAddress().getPort() + "/", "test-key"));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void linksAreFullAddressesWithoutTheKey() {
        String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/storage/v1/object/";
        var upload = storage.createUploadLink("files", "a.pdf", "application/pdf");
        assertEquals(base + "upload/sign/files/a.pdf?token=t", upload.url());
        assertEquals(Map.of("Content-Type", "application/pdf"), upload.headers());
        assertEquals(base + "sign/files/a.pdf?token=t", storage.createDownloadLink("files", "a.pdf", Duration.ofMinutes(5), null));
        assertEquals(base + "sign/files/a.pdf?token=t&download=lab%20%26%20x.pdf", storage.createDownloadLink("files", "a.pdf", Duration.ofMinutes(5), "lab & x.pdf"));
        assertTrue(requests.getLast().contains("\"expiresIn\":300"));
        assertTrue(requests.stream().allMatch(request -> request.contains("key=test-key")));
    }

    @Test
    void aFileIsCheckedByItsRealSizeAndFirstBytes() {
        StoredObject found = storage.find("files", "a.pdf").orElseThrow();
        assertEquals(5000, found.size());
        assertEquals("application/pdf", found.contentType());
        assertArrayEquals("%PDF-1.7 and the".getBytes(StandardCharsets.US_ASCII), found.start());
        assertTrue(requests.getLast().contains("range=bytes=0-15"));
        assertTrue(storage.find("files", "missing.pdf").isEmpty());
        storage.delete("files", List.of("a.pdf"));
        assertTrue(requests.getLast().startsWith("DELETE /storage/v1/object/files") && requests.getLast().contains("{\"prefixes\":[\"a.pdf\"]}"));
    }

    @Test
    void failuresAndMissingSettingsGiveAClearMessage() {
        assertEquals(503, assertThrows(HmsDomainException.class, () -> storage.find("files", "refused.pdf")).getStatusCode().value());
        SupabaseStorageService none = new SupabaseStorageService(properties("", ""));
        assertFalse(none.isReady());
        assertEquals("File storage is not set up yet. Ask your administrator.",
                assertThrows(HmsDomainException.class, () -> none.createUploadLink("files", "a.pdf", "application/pdf")).getReason());
        assertFalse(properties("http://x", "test-key").toString().contains("test-key"));
    }

    private static StorageProperties properties(String url, String key) {
        return new StorageProperties(url, key, "avatars", "user-documents", 1, 1, 5);
    }
}
