package dev.fileloft.app.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * Fileloft settings, bound from the {@code fileloft.*} keys in {@code application.yml}.
 *
 * <p>Every value can be overridden without rebuilding, for example with an environment variable such as
 * {@code FILELOFT_UPLOAD_MAXSIZE=50MB} or a profile file like {@code application-hosted.yml}. Invalid or missing values
 * stop the application at startup.
 */
@Validated
@ConfigurationProperties(prefix = "fileloft")
public record FileloftProperties(
        @NotNull @Valid Upload upload,
        @NotNull @Valid Session session,
        @NotNull @Valid Duckdb duckdb) {

    /** Limits for uploaded files. */
    public record Upload(@NotNull DataSize maxSize) {}

    /** Session lifetime. */
    public record Session(@NotNull Duration idleTimeout) {}

    /** Settings applied to each session's in-memory DuckDB database. */
    public record Duckdb(@NotNull DataSize memoryLimit) {}
}
