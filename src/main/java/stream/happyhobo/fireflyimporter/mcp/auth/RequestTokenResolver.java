package stream.happyhobo.fireflyimporter.mcp.auth;

import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.stereotype.Component;

import stream.happyhobo.fireflyimporter.mcp.config.McpAuthProperties;

/**
 * Returns the per-request Firefly bearer token in OAuth mode; null in bearer mode.
 */
@Component
public class RequestTokenResolver {

    private final McpAuthProperties authProperties;

    public RequestTokenResolver(McpAuthProperties authProperties) {
        this.authProperties = authProperties;
    }

    public String resolve(McpTransportContext transportContext) {
        if (!authProperties.isOAuth() || transportContext == null) {
            return null;
        }
        Object value = transportContext.get(McpTransportContextConfiguration.FIREFLY_BEARER_TOKEN);
        if (value instanceof String token && !token.isBlank()) {
            return token;
        }
        return null;
    }
}
