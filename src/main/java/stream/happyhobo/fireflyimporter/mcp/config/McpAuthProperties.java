package stream.happyhobo.fireflyimporter.mcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Inbound authentication for the MCP HTTP endpoint.
 *
 * @param bearerToken expected {@code Authorization: Bearer} token; empty disables auth
 */
@ConfigurationProperties(prefix = "mcp.auth")
public record McpAuthProperties(String bearerToken) {

    public McpAuthProperties {
        bearerToken = bearerToken == null ? "" : bearerToken;
    }
}
