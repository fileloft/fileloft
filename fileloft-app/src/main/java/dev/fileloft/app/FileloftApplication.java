package dev.fileloft.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the Fileloft web application.
 *
 * <p>Not {@code final}: Spring subclasses configuration classes at runtime.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class FileloftApplication {
    public static void main(String[] args) {
        SpringApplication.run(FileloftApplication.class, args);
    }
}
