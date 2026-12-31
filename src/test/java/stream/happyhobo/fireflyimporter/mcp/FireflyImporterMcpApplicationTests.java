package stream.happyhobo.fireflyimporter.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import stream.happyhobo.fireflyimporter.mcp.config.ImporterProperties;
import stream.happyhobo.fireflyimporter.mcp.config.FireflyOAuthProperties;
import stream.happyhobo.fireflyimporter.mcp.config.McpAuthProperties;
import stream.happyhobo.fireflyimporter.mcp.config.McpProperties;

@SpringBootTest
class FireflyImporterMcpApplicationTests {

    @Autowired
    ImporterProperties importerProperties;

    @Autowired
    McpAuthProperties mcpAuthProperties;

    @Autowired
    McpProperties mcpProperties;

    @Autowired
    FireflyOAuthProperties fireflyOAuthProperties;

    @Test
    void contextLoads() {
        assertThat(importerProperties.baseUrl()).hasToString("http://localhost:8081");
        assertThat(importerProperties.accessToken()).isEmpty();
        assertThat(importerProperties.autoImportSecret()).isEmpty();
        assertThat(importerProperties.requestTimeout()).isEqualTo(Duration.ofMinutes(10));
        assertThat(mcpAuthProperties.mode()).isEqualTo("bearer");
        assertThat(mcpAuthProperties.bearerToken()).isEmpty();
        assertThat(mcpProperties.baseUrl()).isEqualTo("http://localhost:8080");
        assertThat(fireflyOAuthProperties.baseUrl()).isEmpty();
        assertThat(fireflyOAuthProperties.internalBaseUrl()).isEmpty();
    }
}
