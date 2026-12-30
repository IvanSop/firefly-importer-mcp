package stream.happyhobo.fireflyimporter.mcp.config;

import java.net.URI;
import java.util.Objects;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MCP server public settings.
 *
 * @param publicUrl URL at which clients and browsers reach this MCP server, without a trailing slash
 */
@ConfigurationProperties(prefix = "mcp")
public record McpProperties(URI publicUrl) {

    public McpProperties {
        Objects.requireNonNull(publicUrl, "mcp.public-url must be set");
        publicUrl = URI.create(publicUrl.toString().replaceAll("/+$", ""));
    }

    public String baseUrl() {
        return publicUrl.toString();
    }
}
