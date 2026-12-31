package stream.happyhobo.fireflyimporter.mcp.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URI;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import stream.happyhobo.fireflyimporter.mcp.config.FireflyOAuthProperties;
import stream.happyhobo.fireflyimporter.mcp.config.McpProperties;

class OAuthControllerTests {

    private MockRestServiceServer server;
    private OAuthController controller;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.baseUrl("http://firefly.test").build();
        controller = new OAuthController(
                new McpProperties(URI.create("http://mcp.test:8080/")),
                new FireflyOAuthProperties("http://firefly.test/", ""),
                restClient);
    }

    @Test
    void protectedResourceMetadataPointsToMcp() {
        Map<String, Object> metadata = controller.protectedResourceMetadata();

        assertThat(metadata.get("resource")).isEqualTo("http://mcp.test:8080/mcp");
        assertThat(metadata.get("authorization_servers")).isEqualTo(java.util.List.of("http://mcp.test:8080"));
    }

    @Test
    void authorizationServerMetadataExposesProxyEndpoints() {
        Map<String, Object> metadata = controller.authorizationServerMetadata();

        assertThat(metadata.get("issuer")).isEqualTo("http://mcp.test:8080");
        assertThat(metadata.get("authorization_endpoint")).isEqualTo("http://mcp.test:8080/oauth/authorize");
        assertThat(metadata.get("token_endpoint")).isEqualTo("http://mcp.test:8080/oauth/token");
        assertThat(metadata.get("code_challenge_methods_supported")).isEqualTo(java.util.List.of("S256"));
    }

    @Test
    void authorizeRedirectsToFireflyAndStripsResourceParameter() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth/authorize");
        request.setQueryString("client_id=4&redirect_uri=http%3A%2F%2Fwebui%2Fcallback&state=abc"
                + "&code_challenge=xyz&code_challenge_method=S256&resource=http%3A%2F%2Fmcp.test%3A8080%2Fmcp");

        ResponseEntity<Void> response = controller.authorize(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(response.getHeaders().getLocation().toString())
                .isEqualTo("http://firefly.test/oauth/authorize?client_id=4"
                        + "&redirect_uri=http%3A%2F%2Fwebui%2Fcallback&state=abc"
                        + "&code_challenge=xyz&code_challenge_method=S256");
    }

    @Test
    void tokenProxiesFormToFireflyAndStripsResourceParameter() {
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("grant_type", "authorization_code");
        params.add("code", "the-code");
        params.add("client_id", "4");
        params.add("redirect_uri", "http://webui/callback");
        params.add("code_verifier", "verifier");
        params.add("resource", "http://mcp.test:8080/mcp");
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION, "Basic Y2xpZW50OnNlY3JldA==");

        server.expect(requestTo("http://firefly.test/oauth/token"))
                .andExpect(method(POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Basic Y2xpZW50OnNlY3JldA=="))
                .andExpect(content().string(containsString("grant_type=authorization_code")))
                .andExpect(content().string(containsString("code_verifier=verifier")))
                .andExpect(content().string(not(containsString("resource="))))
                .andRespond(withSuccess(
                        "{\"token_type\":\"Bearer\",\"access_token\":\"at\",\"refresh_token\":\"rt\"}",
                        MediaType.APPLICATION_JSON));

        ResponseEntity<String> response = controller.token(params, headers);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("\"access_token\":\"at\"");
        assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        server.verify();
    }

    @Test
    void authorizeWithoutResourceKeepsQueryUnchanged() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth/authorize");
        request.setQueryString("client_id=4&state=abc");

        ResponseEntity<Void> response = controller.authorize(request);

        assertThat(response.getHeaders().getLocation().toString())
                .isEqualTo("http://firefly.test/oauth/authorize?client_id=4&state=abc");
    }
}
