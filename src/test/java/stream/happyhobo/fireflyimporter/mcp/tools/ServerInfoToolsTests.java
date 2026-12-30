package stream.happyhobo.fireflyimporter.mcp.tools;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ServerInfoToolsTests {

    @Test
    void pingReturnsPong() {
        assertThat(new ServerInfoTools().ping()).isEqualTo("pong");
    }
}
