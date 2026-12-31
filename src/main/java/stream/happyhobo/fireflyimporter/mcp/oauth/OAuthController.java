package stream.happyhobo.fireflyimporter.mcp.oauth;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import stream.happyhobo.fireflyimporter.mcp.config.FireflyOAuthProperties;
import stream.happyhobo.fireflyimporter.mcp.config.McpProperties;

/**
 * OAuth 2.1 metadata for MCP clients plus authorize/token pass-through to Firefly III.
 * <p>
 * Tokens are issued by Firefly III and stored by the MCP client (Open WebUI). This server
 * only advertises endpoints and forwards the authorize/token requests, stripping the RFC
 * 8707 {@code resource} parameter that Firefly does not use.
 */
@RestController
@ConditionalOnProperty(prefix = "mcp.auth", name = "mode", havingValue = "oauth")
public class OAuthController {

    private static final Logger log = LoggerFactory.getLogger(OAuthController.class);

    private final String publicUrl;
    private final String fireflyBaseUrl;
    private final RestClient fireflyOAuthRestClient;

    public OAuthController(McpProperties mcpProperties, FireflyOAuthProperties oauthProperties,
            @Qualifier("fireflyOAuthRestClient") RestClient fireflyOAuthRestClient) {
        this.publicUrl = mcpProperties.baseUrl();
        this.fireflyBaseUrl = oauthProperties.requireBaseUrl().toString();
        this.fireflyOAuthRestClient = fireflyOAuthRestClient;
    }

    @GetMapping({ "/.well-known/oauth-protected-resource", "/.well-known/oauth-protected-resource/mcp" })
    public Map<String, Object> protectedResourceMetadata() {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("resource", publicUrl + "/mcp");
        metadata.put("authorization_servers", List.of(publicUrl));
        metadata.put("bearer_methods_supported", List.of("header"));
        return metadata;
    }

    @GetMapping({ "/.well-known/oauth-authorization-server", "/.well-known/openid-configuration" })
    public Map<String, Object> authorizationServerMetadata() {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("issuer", publicUrl);
        metadata.put("authorization_endpoint", publicUrl + "/oauth/authorize");
        metadata.put("token_endpoint", publicUrl + "/oauth/token");
        metadata.put("response_types_supported", List.of("code"));
        metadata.put("grant_types_supported", List.of("authorization_code", "refresh_token"));
        metadata.put("code_challenge_methods_supported", List.of("S256"));
        metadata.put("token_endpoint_auth_methods_supported",
                List.of("none", "client_secret_post", "client_secret_basic"));
        return metadata;
    }

    @GetMapping("/oauth/authorize")
    public ResponseEntity<Void> authorize(HttpServletRequest request) {
        String query = stripQueryParam(request.getQueryString(), "resource");
        String target = fireflyBaseUrl + "/oauth/authorize" + (query.isEmpty() ? "" : "?" + query);
        URI location = URI.create(target);
        log.info("OAuth authorize redirect -> {}://{}{}", location.getScheme(), location.getAuthority(),
                location.getPath());
        return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
    }

    @PostMapping(value = "/oauth/token", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<String> token(@RequestParam MultiValueMap<String, String> params,
            @RequestHeader HttpHeaders headers) {
        MultiValueMap<String, String> forwarded = new LinkedMultiValueMap<>(params);
        forwarded.remove("resource");

        String authorization = headers.getFirst(HttpHeaders.AUTHORIZATION);
        long start = System.nanoTime();
        try {
            ResponseEntity<String> tokenResponse = fireflyOAuthRestClient.post()
                    .uri("/oauth/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .headers(httpHeaders -> {
                        if (authorization != null && !authorization.isBlank()) {
                            httpHeaders.set(HttpHeaders.AUTHORIZATION, authorization);
                        }
                    })
                    .body(forwarded)
                    .exchange((request, response) -> {
                        String body = response.getBody() == null ? ""
                                : new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                        ResponseEntity.BodyBuilder builder = ResponseEntity.status(response.getStatusCode())
                                .header(HttpHeaders.CACHE_CONTROL, "no-store");
                        MediaType contentType = response.getHeaders().getContentType();
                        if (contentType != null) {
                            builder.contentType(contentType);
                        }
                        return builder.body(body);
                    });
            log.info("OAuth token proxy -> {} ({} ms)", tokenResponse.getStatusCode().value(),
                    (System.nanoTime() - start) / 1_000_000);
            return tokenResponse;
        }
        catch (RuntimeException e) {
            log.warn("OAuth token proxy failed: {} ({} ms)", e.getClass().getSimpleName(),
                    (System.nanoTime() - start) / 1_000_000);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body("{\"error\":\"temporarily_unavailable\","
                            + "\"error_description\":\"Could not reach Firefly III OAuth token endpoint\"}");
        }
    }

    private static String stripQueryParam(String query, String name) {
        if (query == null || query.isEmpty()) {
            return "";
        }
        return Arrays.stream(query.split("&"))
                .filter(part -> !part.isEmpty())
                .filter(part -> {
                    int equals = part.indexOf('=');
                    String key = equals >= 0 ? part.substring(0, equals) : part;
                    return !name.equals(URLDecoder.decode(key, StandardCharsets.UTF_8));
                })
                .collect(Collectors.joining("&"));
    }
}
