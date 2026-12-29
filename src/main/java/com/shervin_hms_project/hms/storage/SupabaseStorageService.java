package com.shervin_hms_project.hms.storage;

import com.shervin_hms_project.hms.enums.FileKind;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

/** Files in Supabase Storage. The secret key stays on this server; the browser only gets signed links. */
@Service
@EnableConfigurationProperties(StorageProperties.class)
public class SupabaseStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(SupabaseStorageService.class);

    private final boolean ready;
    private final String base;
    private final RestClient client;

    public SupabaseStorageService(StorageProperties properties) {
        this.ready = properties.isComplete();
        this.base = ready ? properties.url().trim().replaceAll("/+$", "") + "/storage/v1" : null;
        this.client = ready ? createClient(properties.secretKey().trim()) : null;
        if (!ready) {
            log.warn("SUPABASE_URL or SUPABASE_SECRET_KEY is not set. Photos and documents cannot be uploaded or opened.");
        }
    }

    @Override
    public boolean isReady() {
        return ready;
    }

    @Override
    public UploadLink createUploadLink(String bucket, String path, String contentType) {
        Map<?, ?> answer = call("create an upload link", () -> client.post()
                .uri(uri("/object/upload/sign/" + bucket + "/" + path)).body(Map.of()).retrieve().body(Map.class));
        return new UploadLink(base + text(answer, "url"), HttpMethod.PUT.name(), Map.of(HttpHeaders.CONTENT_TYPE, contentType));
    }

    @Override
    public Optional<StoredObject> find(String bucket, String path) {
        return call("check a file", () -> {
            Map<?, ?> info;
            try {
                info = client.get().uri(uri("/object/info/" + bucket + "/" + path)).retrieve().body(Map.class);
            } catch (RestClientResponseException e) {
                if (isNotFound(e)) {
                    return Optional.empty();
                }
                throw e;
            }
            if (info == null || !(info.get("size") instanceof Number size)) {
                throw new RestClientException("No size in the answer");
            }
            byte[] start = client.get().uri(uri("/object/authenticated/" + bucket + "/" + path))
                    .header(HttpHeaders.RANGE, "bytes=0-" + (FileKind.START_LENGTH - 1))
                    // Reads only the start, also if the whole file were sent.
                    .exchange((request, response) -> {
                        if (response.getStatusCode().isError()) {
                            throw new RestClientException("Status " + response.getStatusCode().value());
                        }
                        return response.getBody().readNBytes(FileKind.START_LENGTH);
                    });
            return Optional.of(new StoredObject(size.longValue(), text(info, "content_type"), start));
        });
    }

    @Override
    public String createDownloadLink(String bucket, String path, Duration life, String downloadName) {
        Map<?, ?> answer = call("create a download link", () -> client.post()
                .uri(uri("/object/sign/" + bucket + "/" + path)).body(Map.of("expiresIn", life.toSeconds()))
                .retrieve().body(Map.class));
        String link = base + text(answer, "signedURL");
        return downloadName == null ? link
                : link + "&download=" + URLEncoder.encode(downloadName, StandardCharsets.UTF_8).replace("+", "%20");
    }

    @Override
    public String publicUrl(String bucket, String path) {
        return ready ? base + "/object/public/" + bucket + "/" + path : null;
    }

    @Override
    public void delete(String bucket, List<String> paths) {
        call("delete files", () -> client.method(HttpMethod.DELETE).uri(uri("/object/" + bucket))
                .body(Map.of("prefixes", paths)).retrieve().toBodilessEntity());
    }

    private static RestClient createClient(String secretKey) {
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        requests.setReadTimeout(Duration.ofSeconds(15));
        return RestClient.builder().requestFactory(requests).defaultHeader("apikey", secretKey).build();
    }

    private URI uri(String path) {
        return URI.create(base + path);
    }

    /** Neither the log nor the message has the address or the answer, because links in them can open a file. */
    private <T> T call(String what, Supplier<T> work) {
        if (!ready) {
            throw new HmsDomainException(SERVICE_UNAVAILABLE, "File storage is not set up yet. Ask your administrator.");
        }
        try {
            return work.get();
        } catch (RestClientResponseException e) {
            log.error("File storage could not {}: status {}", what, e.getStatusCode().value());
        } catch (RestClientException e) {
            log.error("File storage could not {}: {}", what, e.getClass().getSimpleName());
        }
        throw new HmsDomainException(SERVICE_UNAVAILABLE, "File storage did not answer. Try again in a moment.");
    }

    /** Supabase answers 400 for a missing file and gives the 404 in the body. */
    private static boolean isNotFound(RestClientResponseException e) {
        return e.getStatusCode().value() == 404
                || e.getStatusCode().value() == 400 && e.getResponseBodyAsString().contains("\"404\"");
    }

    private static String text(Map<?, ?> answer, String key) {
        if (answer == null || !(answer.get(key) instanceof String value)) {
            throw new HmsDomainException(SERVICE_UNAVAILABLE, "File storage gave an answer HMS does not understand.");
        }
        return value;
    }
}
