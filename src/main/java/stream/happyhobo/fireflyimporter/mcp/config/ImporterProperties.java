package stream.happyhobo.fireflyimporter.mcp.config;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Connection settings for the Firefly III Data Importer instance.
 *
 * @param baseUrl base URL of the data importer, without a trailing slash
 * @param accessToken Firefly III Personal Access Token sent to the importer as Bearer
 * @param autoImportSecret value of AUTO_IMPORT_SECRET configured on the importer
 * @param requestTimeout timeout for calls to the importer, including long-running imports
 */
@ConfigurationProperties(prefix = "firefly.importer")
public record ImporterProperties(URI baseUrl, String accessToken, String autoImportSecret,
        Duration requestTimeout) {

    public ImporterProperties {
        Objects.requireNonNull(baseUrl, "firefly.importer.base-url must be set");
        accessToken = accessToken == null ? "" : accessToken;
        autoImportSecret = autoImportSecret == null ? "" : autoImportSecret;
        requestTimeout = requestTimeout == null ? Duration.ofMinutes(10) : requestTimeout;
    }
}
