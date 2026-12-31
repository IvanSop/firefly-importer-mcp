package stream.happyhobo.fireflyimporter.mcp.client;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import stream.happyhobo.fireflyimporter.mcp.config.ImporterProperties;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * HTTP client for the Firefly III Data Importer API and its secret-gated auto endpoints.
 */
@Service
public class ImporterClient {

    private static final Logger log = LoggerFactory.getLogger(ImporterClient.class);

    private static final int MAX_BODY_CHARS = 600;

    private final RestClient restClient;
    private final ImporterProperties properties;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public ImporterClient(RestClient importerRestClient, ImporterProperties properties) {
        this.restClient = importerRestClient;
        this.properties = properties;
    }

    public List<ImportFlow> listImportFlows() {
        return listImportFlows(null);
    }

    public List<ImportFlow> listImportFlows(String bearerToken) {
        ApiResponse response = execute(authorized(restClient.get()
                .uri("/api/import-flows")
                .accept(MediaType.APPLICATION_JSON), bearerToken));
        ensureSuccess(response, "GET /api/import-flows");
        return List.of(readJson(response, ImportFlow[].class));
    }

    public ValidationResult validateImportFlow(String flow) {
        return validateImportFlow(flow, null);
    }

    public ValidationResult validateImportFlow(String flow, String bearerToken) {
        if (flow == null || flow.isBlank()) {
            throw new ImporterApiException("flow is required.");
        }
        String cleaned = flow.trim();
        if (!cleaned.matches("[A-Za-z0-9_-]+")) {
            throw new ImporterApiException("Invalid flow key: " + cleaned);
        }
        ApiResponse response = execute(authorized(restClient.get()
                .uri("/api/import-flows/validate/{flow}", cleaned)
                .accept(MediaType.APPLICATION_JSON), bearerToken));
        ensureSuccess(response, "GET /api/import-flows/validate/" + cleaned);
        return readJson(response, ValidationResult.class);
    }

    public String autoUpload(String configJson, String importableFileBase64, String importableFileName) {
        return autoUpload(configJson, importableFileBase64, importableFileName, null);
    }

    public String autoUpload(String configJson, String importableFileBase64, String importableFileName,
            String bearerToken) {
        String secret = requireSecret();
        if (configJson == null || configJson.isBlank()) {
            throw new ImporterApiException("configJson is required.");
        }

        MultipartBodyBuilder multipart = new MultipartBodyBuilder();
        multipart.part("secret", secret);
        multipart.part("json", resource(configJson.getBytes(StandardCharsets.UTF_8), "config.json"))
                .contentType(MediaType.APPLICATION_JSON);
        if (importableFileBase64 != null && !importableFileBase64.isBlank()) {
            byte[] bytes = decodeBase64(importableFileBase64);
            String filename = safeFilename(importableFileName, "import.csv");
            multipart.part("importable", resource(bytes, filename))
                    .contentType(MediaTypeFactory.getMediaType(filename)
                            .orElse(MediaType.APPLICATION_OCTET_STREAM));
        }

        ApiResponse response = execute(authorized(restClient.post()
                .uri("/autoupload")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .accept(MediaType.APPLICATION_JSON)
                .body(multipart.build()), bearerToken));
        return extractMessage(response, "auto-upload");
    }

    private RestClient.RequestHeadersSpec<?> authorized(RestClient.RequestHeadersSpec<?> spec,
            String requestToken) {
        String token = requestToken != null && !requestToken.isBlank() ? requestToken : properties.accessToken();
        if (token == null || token.isBlank()) {
            return spec;
        }
        return spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private String requireSecret() {
        String secret = properties.autoImportSecret();
        if (secret == null || secret.isBlank()) {
            throw new ImporterApiException(
                    "AUTO_IMPORT_SECRET is not configured for this MCP server. "
                            + "Set FIREFLY_IMPORTER_AUTO_IMPORT_SECRET to the importer's AUTO_IMPORT_SECRET.");
        }
        if (secret.length() < 16) {
            throw new ImporterApiException("The configured AUTO_IMPORT_SECRET must be at least 16 characters.");
        }
        return secret;
    }

    private static byte[] decodeBase64(String value) {
        try {
            return Base64.getDecoder().decode(value.replaceAll("\\s+", ""));
        }
        catch (IllegalArgumentException e) {
            throw new ImporterApiException("importableFileBase64 is not valid base64.");
        }
    }

    private static ByteArrayResource resource(byte[] bytes, String filename) {
        return new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
    }

    private static String safeFilename(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String name = raw.trim().replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\r\\n\"]", "_");
        return name.isBlank() ? fallback : name;
    }

    private String extractMessage(ApiResponse response, String operation) {
        ensureSuccess(response, operation);
        try {
            JsonNode node = jsonMapper.readTree(response.body());
            if (node != null && node.isObject()) {
                if (node.hasNonNull("error")) {
                    throw new ImporterApiException("Importer " + operation + " failed: " + node.get("error").asText());
                }
                if (node.hasNonNull("message")) {
                    return node.get("message").asText();
                }
            }
        }
        catch (ImporterApiException e) {
            throw e;
        }
        catch (RuntimeException ignored) {
            // Fall through to the unexpected-response error below.
        }
        throw new ImporterApiException(
                "Unexpected response from importer for " + operation + ": " + humanText(response.body()));
    }

    private <T> T readJson(ApiResponse response, Class<T> type) {
        try {
            return jsonMapper.readValue(response.body(), type);
        }
        catch (RuntimeException e) {
            throw new ImporterApiException(
                    "Importer returned invalid JSON (HTTP " + response.status() + "): " + humanText(response.body()), e);
        }
    }

    private void ensureSuccess(ApiResponse response, String operation) {
        if (response.status() < 200 || response.status() >= 300) {
            String detail = jsonErrorDetail(response.body());
            if (detail == null) {
                detail = humanText(response.body());
            }
            throw new ImporterApiException(
                    "Importer call failed for " + operation + " (HTTP " + response.status() + "): "
                            + detail);
        }
    }

    private String jsonErrorDetail(String body) {
        try {
            JsonNode node = jsonMapper.readTree(body);
            if (node != null && node.isObject()) {
                if (node.hasNonNull("error")) {
                    return node.get("error").asText();
                }
                if (node.hasNonNull("message")) {
                    return node.get("message").asText();
                }
            }
        }
        catch (RuntimeException ignored) {
            // Not JSON; fall back to the plain-text rendering.
        }
        return null;
    }

    private ApiResponse execute(RestClient.RequestHeadersSpec<?> spec) {
        long start = System.nanoTime();
        try {
            return spec.exchange((request, response) -> {
                byte[] bytes = response.getBody() == null ? new byte[0] : response.getBody().readAllBytes();
                log.info("Importer {} {} -> {} ({} ms)", request.getMethod(), request.getURI().getPath(),
                        response.getStatusCode().value(), (System.nanoTime() - start) / 1_000_000);
                return new ApiResponse(response.getStatusCode().value(),
                        new String(bytes, StandardCharsets.UTF_8));
            });
        }
        catch (RuntimeException e) {
            log.warn("Importer request failed: {} ({} ms)", e.getClass().getSimpleName(),
                    (System.nanoTime() - start) / 1_000_000);
            throw new ImporterApiException("Could not reach the data importer at " + properties.baseUrl() + ": "
                    + e.getMessage(), e);
        }
    }

    private static String humanText(String body) {
        if (body == null || body.isBlank()) {
            return "(empty response)";
        }
        String text = body;
        if (text.stripLeading().startsWith("<")) {
            Map<String, String> entities = new LinkedHashMap<>();
            entities.put("&nbsp;", " ");
            entities.put("&amp;", "&");
            entities.put("&quot;", "\"");
            entities.put("&#039;", "'");
            entities.put("&lt;", "<");
            entities.put("&gt;", ">");
            text = text.replaceAll("(?s)<script[^>]*>.*?</script>", " ");
            text = text.replaceAll("(?s)<style[^>]*>.*?</style>", " ");
            text = text.replaceAll("(?s)<[^>]+>", " ");
            for (Map.Entry<String, String> entry : entities.entrySet()) {
                text = text.replace(entry.getKey(), entry.getValue());
            }
        }
        text = text.replaceAll("\\s+", " ").trim();
        if (text.length() > MAX_BODY_CHARS) {
            text = text.substring(0, MAX_BODY_CHARS) + "...";
        }
        return text.isEmpty() ? "(empty response)" : text;
    }

    private record ApiResponse(int status, String body) {
    }
}
