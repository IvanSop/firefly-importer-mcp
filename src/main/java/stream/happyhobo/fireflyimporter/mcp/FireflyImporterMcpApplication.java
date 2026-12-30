package stream.happyhobo.fireflyimporter.mcp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FireflyImporterMcpApplication {

    public static void main(String[] args) {
        SpringApplication.run(FireflyImporterMcpApplication.class, args);
    }
}
