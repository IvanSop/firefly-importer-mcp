package stream.happyhobo.fireflyimporter.mcp.config;

import java.util.Locale;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Inbound authentication for the MCP HTTP endpoint.
 *
 * @param mode {@code bearer} for a static MCP key, {@code oauth} for Firefly OAuth via Open WebUI
 * @param bearerToken expected {@code Authorization: Bearer} token in bearer mode; empty disables auth
 */
@ConfigurationProperties(prefix = "mcp.auth")
public record McpAuthProperties(String mode, String bearerToken) {

    public McpAuthProperties {
        mode = (mode == null || mode.isBlank()) ? "bearer" : mode.trim().toLowerCase(Locale.ROOT);
        if (!"bearer".equals(mode) && !"oauth".equals(mode)) {
            throw new IllegalArgumentException("mcp.auth.mode must be 'bearer' or 'oauth', got: " + mode);
        }
        bearerToken = bearerToken == null ? "" : bearerToken;
    }

    public boolean isOAuth() {
        return "oauth".equals(mode);
    }

    public boolean isBearer() {
        return "bearer".equals(mode);
    }
}
