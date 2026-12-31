package stream.happyhobo.fireflyimporter.mcp.config;

import java.net.URI;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Firefly III OAuth settings, used only when {@code mcp.auth.mode=oauth}.
 *
 * @param baseUrl browser-facing Firefly III base URL, without a trailing slash
 * @param internalBaseUrl optional server-side Firefly III base URL used for token
 * requests; falls back to {@code baseUrl}
 */
@ConfigurationProperties(prefix = "firefly.oauth")
public record FireflyOAuthProperties(String baseUrl, String internalBaseUrl) {

    public FireflyOAuthProperties {
        baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        internalBaseUrl = internalBaseUrl == null ? "" : internalBaseUrl.trim().replaceAll("/+$", "");
    }

    public URI requireBaseUrl() {
        if (baseUrl.isBlank()) {
            throw new IllegalStateException(
                    "firefly.oauth.base-url (FIREFLY_III_URL) must be set when mcp.auth.mode=oauth");
        }
        return URI.create(baseUrl);
    }

    public URI requireInternalBaseUrl() {
        if (internalBaseUrl.isBlank()) {
            return requireBaseUrl();
        }
        return URI.create(internalBaseUrl);
    }
}
