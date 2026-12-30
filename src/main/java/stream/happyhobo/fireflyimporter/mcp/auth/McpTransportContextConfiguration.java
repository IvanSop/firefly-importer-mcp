package stream.happyhobo.fireflyimporter.mcp.auth;

import java.util.Map;

import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStreamableServerTransportProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

/**
 * Makes the incoming Authorization bearer token available to tool methods.
 */
@Configuration(proxyBeanMethods = false)
public class McpTransportContextConfiguration {

    public static final String FIREFLY_BEARER_TOKEN = "fireflyBearerToken";

    @Bean
    McpServerCustomizer<WebMvcStreamableServerTransportProvider.Builder> authorizationContextCustomizer() {
        return builder -> builder.contextExtractor(request -> {
            String header = request.headers().firstHeader(HttpHeaders.AUTHORIZATION);
            if (header == null || !header.startsWith("Bearer ")) {
                return McpTransportContext.EMPTY;
            }
            String token = header.substring("Bearer ".length()).trim();
            if (token.isEmpty()) {
                return McpTransportContext.EMPTY;
            }
            return McpTransportContext.create(Map.of(FIREFLY_BEARER_TOKEN, token));
        });
    }
}
