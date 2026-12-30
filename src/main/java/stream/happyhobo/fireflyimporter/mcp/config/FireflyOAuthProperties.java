package stream.happyhobo.fireflyimporter.mcp.config;

import java.net.URI;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Firefly III OAuth settings, used only when {@code mcp.auth.mode=oauth}.
 *
 * @param baseUrl Firefly III base URL, without a trailing slash
 */
@ConfigurationProperties(prefix = "firefly.oauth")
public record FireflyOAuthProperties(String baseUrl) {

    public FireflyOAuthProperties {
        baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
    }

    public URI requireBaseUrl() {
        if (baseUrl.isBlank()) {
            throw new IllegalStateException(
                    "firefly.oauth.base-url (FIREFLY_III_URL) must be set when mcp.auth.mode=oauth");
        }
        return URI.create(baseUrl);
    }
}
