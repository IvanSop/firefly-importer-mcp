package stream.happyhobo.fireflyimporter.mcp.tools;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import io.modelcontextprotocol.common.McpTransportContext;
import stream.happyhobo.fireflyimporter.mcp.auth.RequestTokenResolver;
import stream.happyhobo.fireflyimporter.mcp.client.ImporterClient;

/**
 * Sends files over HTTP, so the importer does not need to share this server's filesystem.
 */
@Component
public class AutoUploadTools {

    private final ImporterClient importerClient;
    private final RequestTokenResolver tokenResolver;

    public AutoUploadTools(ImporterClient importerClient, RequestTokenResolver tokenResolver) {
        this.importerClient = importerClient;
        this.tokenResolver = tokenResolver;
    }

    @McpTool(name = "auto_upload", description = "Upload an import configuration JSON (as text) and optionally an importable file (base64-encoded CSV, CAMT, ...) to the importer's /autoupload endpoint and run the import. Requires CAN_POST_FILES=true and AUTO_IMPORT_SECRET on the importer. No filesystem access is needed on the MCP server. Synchronous and can take a long time.")
    public String autoUpload(
            @McpToolParam(description = "Full contents of the importer JSON configuration file.", required = true) String configJson,
            @McpToolParam(description = "Base64-encoded contents of the importable file (CSV, CAMT, ...). Omit for config-only flows.", required = false) String importableFileBase64,
            @McpToolParam(description = "Filename for the importable file, for example transactions.csv. Optional; defaults to import.csv.", required = false) String importableFileName,
            McpTransportContext transportContext) {
        return importerClient.autoUpload(configJson, importableFileBase64, importableFileName,
                tokenResolver.resolve(transportContext));
    }
}
