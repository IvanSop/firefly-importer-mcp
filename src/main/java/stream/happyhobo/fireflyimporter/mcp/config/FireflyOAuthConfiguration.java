package stream.happyhobo.fireflyimporter.mcp.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "mcp.auth", name = "mode", havingValue = "oauth")
public class FireflyOAuthConfiguration {

    @Bean
    @Qualifier("fireflyOAuthRestClient")
    RestClient fireflyOAuthRestClient(FireflyOAuthProperties properties) {
        return RestClient.builder()
                .baseUrl(properties.requireInternalBaseUrl().toString())
                .build();
    }
}
