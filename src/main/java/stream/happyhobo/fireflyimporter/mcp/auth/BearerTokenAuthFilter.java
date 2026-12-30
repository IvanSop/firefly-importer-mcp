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

    private final byte[] expectedToken;

    public BearerTokenAuthFilter(McpAuthProperties properties) {
        String token = properties.bearerToken();
        this.expectedToken = token.getBytes(StandardCharsets.UTF_8);
        if (token.isBlank()) {
            log.warn("mcp.auth.bearer-token is not set; the MCP endpoint is unauthenticated.");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (expectedToken.length == 0) {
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
            unauthorized(response);
            return;
        }
        String presented = header.substring(BEARER_PREFIX.length()).trim();
        byte[] presentedBytes = presented.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expectedToken, presentedBytes)) {
            unauthorized(response);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static void unauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"firefly-importer-mcp\"");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"unauthorized\"}");
    }
}
