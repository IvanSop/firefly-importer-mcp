package stream.happyhobo.fireflyimporter.mcp.client;

/**
 * Response of {@code GET /api/import-flows/validate/{flow}}.
 */
public record ValidationResult(String result, String message) {
}
