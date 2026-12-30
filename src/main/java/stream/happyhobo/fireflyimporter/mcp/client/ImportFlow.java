package stream.happyhobo.fireflyimporter.mcp.client;

/**
 * One provider entry returned by {@code GET /api/import-flows}.
 */
public record ImportFlow(String key, boolean enabled, boolean authenticated, String explanation, String title) {
}
