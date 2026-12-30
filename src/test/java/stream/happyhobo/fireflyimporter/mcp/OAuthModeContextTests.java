package stream.happyhobo.fireflyimporter.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import stream.happyhobo.fireflyimporter.mcp.oauth.OAuthController;

@SpringBootTest(properties = {
        "mcp.auth.mode=oauth",
        "mcp.public-url=http://mcp.test:8080",
        "firefly.oauth.base-url=http://firefly.test"
})
class OAuthModeContextTests {

    @Autowired
    OAuthController oauthController;

    @Test
    void oauthEndpointsRegisteredInOAuthMode() {
        assertThat(oauthController).isNotNull();
        assertThat(oauthController.authorizationServerMetadata().get("token_endpoint"))
                .isEqualTo("http://mcp.test:8080/oauth/token");
    }
}
