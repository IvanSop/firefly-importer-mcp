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

    @McpTool(name = "auto_upload", description = "Upload an import configuration JSON file and optionally an importable file (CSV, CAMT, ...) to the importer's /autoupload endpoint and run the import. Requires CAN_POST_FILES=true and AUTO_IMPORT_SECRET on the importer. File paths are read on the MCP server, not the importer; files are sent over HTTP. Synchronous and can take a long time.")
    public String autoUpload(
            @McpToolParam(description = "Absolute path, on the MCP server, to the importer JSON configuration file.", required = true) String configJsonPath,
            @McpToolParam(description = "Absolute path, on the MCP server, to the importable file (CSV, CAMT, ...). Omit for config-only flows.", required = false) String importableFilePath,
            McpTransportContext transportContext) {
        return importerClient.autoUpload(configJsonPath, importableFilePath, tokenResolver.resolve(transportContext));
    }
}
