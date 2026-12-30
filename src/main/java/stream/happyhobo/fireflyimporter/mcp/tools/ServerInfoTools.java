package stream.happyhobo.fireflyimporter.mcp.tools;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

/**
 * Placeholder tools that verify the MCP wiring. Replace with importer APIs later.
 */
@Component
public class ServerInfoTools {

    @McpTool(name = "ping", description = "Health check. Returns pong.")
    public String ping() {
        return "pong";
    }
}
