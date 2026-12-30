package stream.happyhobo.fireflyimporter.mcp.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import stream.happyhobo.fireflyimporter.mcp.config.ImporterProperties;

class ImporterClientTests {

    private static final String SECRET = "0123456789abcdef";
    private static final String FIREFLY_TOKEN = "firefly-pat-token";

    private MockRestServiceServer server;
    private RestClient restClient;
    private ImporterClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        restClient = builder.baseUrl("http://importer.test").build();
        client = new ImporterClient(restClient, properties(SECRET));
    }

    @Test
    void listImportFlowsParsesArray() {
        server.expect(requestTo("http://importer.test/api/import-flows"))
                .andRespond(withSuccess("[{\"key\":\"file\",\"enabled\":true,\"authenticated\":false,"
                        + "\"explanation\":\"CSV or CAMT.* files\",\"title\":\"File\"}]", MediaType.APPLICATION_JSON));

        List<ImportFlow> flows = client.listImportFlows();

        assertThat(flows).containsExactly(
                new ImportFlow("file", true, false, "CSV or CAMT.* files", "File"));
        server.verify();
    }

    @Test
    void validateImportFlowParsesResult() {
        server.expect(requestTo("http://importer.test/api/import-flows/validate/simplefin"))
                .andRespond(withSuccess("{\"result\":\"NOK\"}", MediaType.APPLICATION_JSON));

        ValidationResult result = client.validateImportFlow("simplefin");

        assertThat(result.result()).isEqualTo("NOK");
        assertThat(result.message()).isNull();
        server.verify();
    }

    @Test
    void requestsCarryFireflyAccessTokenAsBearer() {
        server.expect(requestTo("http://importer.test/api/import-flows"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + FIREFLY_TOKEN))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(client.listImportFlows()).isEmpty();
        server.verify();
    }

    @Test
    void requestsOmitAuthorizationWhenNoAccessTokenConfigured() {
        ImporterClient noToken = new ImporterClient(restClient, properties("", SECRET));
        server.expect(requestTo("http://importer.test/api/import-flows"))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(noToken.listImportFlows()).isEmpty();
        server.verify();
    }

    @Test
    void requestBearerTokenOverridesConfiguredAccessToken() {
        server.expect(requestTo("http://importer.test/api/import-flows"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer request-firefly-token"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(client.listImportFlows("request-firefly-token")).isEmpty();
        server.verify();
    }

    @Test
    void autoUploadSendsMultipartFiles(@TempDir Path dir) throws IOException {
        Path config = dir.resolve("config.json");
        Path importable = dir.resolve("transactions.csv");
        Files.writeString(config, "{\"version\":3}");
        Files.writeString(importable, "date,amount\n");

        server.expect(requestTo("http://importer.test/autoupload"))
                .andExpect(method(POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + FIREFLY_TOKEN))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, startsWith("multipart/form-data")))
                .andExpect(content().string(containsString("name=\"secret\"")))
                .andExpect(content().string(containsString("name=\"json\"")))
                .andExpect(content().string(containsString("config.json")))
                .andExpect(content().string(containsString("name=\"importable\"")))
                .andExpect(content().string(containsString("transactions.csv")))
                .andRespond(withSuccess("{\"message\":\"Translate the import result to a JSON thing.\"}",
                        MediaType.APPLICATION_JSON));

        String message = client.autoUpload(config.toString(), importable.toString());

        assertThat(message).isEqualTo("Translate the import result to a JSON thing.");
        server.verify();
    }

    @Test
    void autoUploadRequiresConfiguredSecret() {
        ImporterClient noSecret = new ImporterClient(restClient, properties("", ""));

        assertThatThrownBy(() -> noSecret.autoUpload("/tmp/config.json", null))
                .isInstanceOf(ImporterApiException.class)
                .hasMessageContaining("AUTO_IMPORT_SECRET is not configured");
        server.verify();
    }

    @Test
    void autoUploadRejectsMissingFile() {
        assertThatThrownBy(() -> client.autoUpload("/definitely/missing/config.json", null))
                .isInstanceOf(ImporterApiException.class)
                .hasMessageContaining("not a readable file");
        server.verify();
    }

    @Test
    void connectionFailureIsReportedWithBaseUrl() {
        ImporterProperties offline = new ImporterProperties(URI.create("http://127.0.0.1:1"), FIREFLY_TOKEN,
                SECRET, Duration.ofSeconds(1));
        ImporterClient offlineClient = new ImporterClient(
                RestClient.builder().baseUrl("http://127.0.0.1:1").build(), offline);

        assertThatThrownBy(offlineClient::listImportFlows)
                .isInstanceOf(ImporterApiException.class)
                .hasMessageContaining("Could not reach the data importer at http://127.0.0.1:1");
    }

    private static ImporterProperties properties(String secret) {
        return properties(FIREFLY_TOKEN, secret);
    }

    private static ImporterProperties properties(String accessToken, String secret) {
        return new ImporterProperties(URI.create("http://importer.test"), accessToken, secret,
                Duration.ofSeconds(5));
    }
}
