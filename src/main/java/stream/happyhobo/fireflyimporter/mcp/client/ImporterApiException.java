package stream.happyhobo.fireflyimporter.mcp.client;

/**
 * Raised when the data importer rejects a request or cannot be reached.
 */
public class ImporterApiException extends RuntimeException {

    public ImporterApiException(String message) {
        super(message);
    }

    public ImporterApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
