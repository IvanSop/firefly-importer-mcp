package stream.happyhobo.fireflyimporter.mcp.tools;

import java.util.List;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import stream.happyhobo.fireflyimporter.mcp.client.ImportFlow;
import stream.happyhobo.fireflyimporter.mcp.client.ImporterClient;
import stream.happyhobo.fireflyimporter.mcp.client.ValidationResult;

/**
 * Tools for the importer's read-only JSON API.
 */
@Component
public class ImporterApiTools {

    private final ImporterClient importerClient;

    public ImporterApiTools(ImporterClient importerClient) {
        this.importerClient = importerClient;
    }

    @McpTool(name = "list_import_flows", description = "List the import providers (flows) known to the Firefly III Data Importer: key, title, enabled state and explanation.")
    public List<ImportFlow> listImportFlows() {
        return importerClient.listImportFlows();
    }

    @McpTool(name = "validate_import_flow", description = "Validate the configuration of one data importer flow. Returns result OK, NOK or NODATA, plus a message when present.")
    public ValidationResult validateImportFlow(
            @McpToolParam(description = "Flow key, for example file, nordigen, simplefin, lunchflow, sophtron, eb or akahu.", required = true) String flow) {
        return importerClient.validateImportFlow(flow);
    }
}
