package stream.happyhobo.fireflyimporter.mcp.auth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import stream.happyhobo.fireflyimporter.mcp.config.McpAuthProperties;
import stream.happyhobo.fireflyimporter.mcp.config.McpProperties;

/**
 * Protects the MCP endpoint with a static bearer token.
 * <p>
 * Health and other non-MCP endpoints are left open. When no token is configured the
 * filter is disabled and the MCP endpoint is unauthenticated.
 */
@Component
public class BearerTokenAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(BearerTokenAuthFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final McpAuthProperties authProperties;
    private final byte[] expectedToken;
    private final String resourceMetadataUrl;

    public BearerTokenAuthFilter(McpAuthProperties authProperties, McpProperties mcpProperties) {
        this.authProperties = authProperties;
        String token = authProperties.bearerToken();
        this.expectedToken = token.getBytes(StandardCharsets.UTF_8);
        this.resourceMetadataUrl = mcpProperties.baseUrl() + "/.well-known/oauth-protected-resource";
        if (authProperties.isBearer() && token.isBlank()) {
            log.warn("mcp.auth.bearer-token is not set; the MCP endpoint is unauthenticated.");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (authProperties.isBearer() && expectedToken.length == 0) {
            return true;
        }
        String path = request.getRequestURI();
        return !(path.equals("/mcp") || path.startsWith("/mcp/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            log.info("Rejected {} {}: missing bearer token", request.getMethod(), request.getRequestURI());
            unauthorized(response, authProperties.isOAuth());
            return;
        }
        String presented = header.substring(BEARER_PREFIX.length()).trim();
        if (authProperties.isOAuth()) {
            if (presented.isEmpty()) {
                log.info("Rejected {} {}: empty bearer token", request.getMethod(), request.getRequestURI());
                unauthorized(response, true);
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }
        byte[] presentedBytes = presented.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expectedToken, presentedBytes)) {
            log.info("Rejected {} {}: invalid bearer token", request.getMethod(), request.getRequestURI());
            unauthorized(response, false);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void unauthorized(HttpServletResponse response, boolean oauth) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        String challenge = oauth
                ? "Bearer resource_metadata=\"" + resourceMetadataUrl + "\""
                : "Bearer realm=\"firefly-importer-mcp\"";
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"error\":\"unauthorized\"}");
    }
}
