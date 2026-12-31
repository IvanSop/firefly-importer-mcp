package stream.happyhobo.fireflyimporter.mcp.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FireflyOAuthPropertiesTests {

    @Test
    void internalBaseUrlFallsBackToPublicBaseUrl() {
        FireflyOAuthProperties properties = new FireflyOAuthProperties("https://firefly.test/", "");

        assertThat(properties.requireBaseUrl()).hasToString("https://firefly.test");
        assertThat(properties.requireInternalBaseUrl()).hasToString("https://firefly.test");
    }

    @Test
    void internalBaseUrlOverridesTokenBaseUrl() {
        FireflyOAuthProperties properties = new FireflyOAuthProperties(
                "https://firefly.test/", "http://firefly:8080/");

        assertThat(properties.requireBaseUrl()).hasToString("https://firefly.test");
        assertThat(properties.requireInternalBaseUrl()).hasToString("http://firefly:8080");
    }
}
