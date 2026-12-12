package dev.fileloft.app.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

/** Checks that {@link FileloftProperties} binds from configuration and rejects incomplete settings. */
class FileloftPropertiesTests {

    // A tiny Spring context containing only FileloftProperties: no web server, starts in milliseconds.
    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(PropertiesConfig.class);

    @Test
    void bindsValuesWithUnits() {
        runner.withPropertyValues(
                        "fileloft.upload.max-size=10MB",
                        "fileloft.session.idle-timeout=5m",
                        "fileloft.duckdb.memory-limit=512MB")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    FileloftProperties properties = context.getBean(FileloftProperties.class);
                    assertThat(properties.upload().maxSize()).isEqualTo(DataSize.ofMegabytes(10));
                    assertThat(properties.session().idleTimeout()).isEqualTo(Duration.ofMinutes(5));
                    assertThat(properties.duckdb().memoryLimit()).isEqualTo(DataSize.ofMegabytes(512));
                });
    }

    @Test
    void loadsDefaultsFromApplicationYml() {
        // ConfigDataApplicationContextInitializer loads application.yml, as the real application does.
        runner.withInitializer(new ConfigDataApplicationContextInitializer()).run(context -> {
            assertThat(context).hasNotFailed();
            FileloftProperties properties = context.getBean(FileloftProperties.class);
            assertThat(properties.upload().maxSize()).isEqualTo(DataSize.ofMegabytes(100));
            assertThat(properties.session().idleTimeout()).isEqualTo(Duration.ofMinutes(30));
            assertThat(properties.duckdb().memoryLimit()).isEqualTo(DataSize.ofGigabytes(1));
        });
    }

    @Test
    void failsToStartWhenASectionIsMissing() {
        runner.withPropertyValues("fileloft.upload.max-size=10MB", "fileloft.duckdb.memory-limit=512MB")
                .run(context -> assertThat(context).hasFailed());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(FileloftProperties.class)
    static class PropertiesConfig {}
}
