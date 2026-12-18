package dev.fileloft.tables.session;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * One private, in-memory DuckDB database for one session.
 *
 * <p>Closing it destroys the database and deletes the session's temporary spill directory, so nothing is left
 * behind. Use it with try-with-resources, or make sure {@link #close()} is always called.
 */
public final class SessionDatabase implements AutoCloseable {

    private static final long BYTES_PER_MIB = 1024L * 1024L;

    private final Connection connection;
    private final Path tempDirectory;
    /** Table name to the name shown to the user (the original file name), in the order tables were added. */
    private final Map<String, String> tables = new LinkedHashMap<>();

    private boolean closed;

    private SessionDatabase(Connection connection, Path tempDirectory) {
        this.connection = connection;
        this.tempDirectory = tempDirectory;
    }

    /**
     * Opens a new, empty in-memory DuckDB database with Fileloft's safety settings.
     *
     * @param memoryLimitBytes the most memory DuckDB may use for this session; data beyond it spills to a temporary
     *     directory owned by this session
     * @throws IllegalArgumentException if the limit is below 1 MiB
     */
    public static SessionDatabase open(long memoryLimitBytes) throws SQLException, IOException {
        if (memoryLimitBytes < BYTES_PER_MIB) {
            throw new IllegalArgumentException("memory limit must be at least 1 MiB");
        }

        Path tempDirectory = Files.createTempDirectory("fileloft-session-");

        Properties properties = new Properties();
        // Spring's DataSize uses binary units (1MB = 1024 * 1024 bytes), which DuckDB calls MiB.
        properties.setProperty("memory_limit", (memoryLimitBytes / BYTES_PER_MIB) + "MiB");
        properties.setProperty("temp_directory", tempDirectory.toString());
        // Never download extensions: Fileloft makes no outbound network calls.
        properties.setProperty("autoinstall_known_extensions", "false");
        properties.setProperty("autoload_known_extensions", "false");

        try {
            // "jdbc:duckdb:" with nothing after it creates a new in-memory database.
            Connection connection = DriverManager.getConnection("jdbc:duckdb:", properties);
            return new SessionDatabase(connection, tempDirectory);
        } catch (SQLException e) {
            Files.deleteIfExists(tempDirectory);
            throw e;
        }
    }

    /** The open connection to this session's database. */
    public Connection connection() {
        return connection;
    }

    /** The folder DuckDB uses to spill data that does not fit in memory. */
    public Path tempDirectory() {
        return tempDirectory;
    }

    /**
     * Records a table that now holds user data, with the name to show for it.
     *
     * <p>The display name is kept here, in memory, rather than in the database: DuckDB can't take it as a bound
     * parameter in a table comment, and Fileloft never pastes user text into SQL.
     *
     * @param tableName the table's name in the database
     * @param displayName the name to show the user, usually the original file name
     */
    public synchronized void addTable(String tableName, String displayName) {
        tables.put(Objects.requireNonNull(tableName, "tableName"), Objects.requireNonNull(displayName, "displayName"));
    }

    /**
     * Forgets a table that was removed from the database.
     *
     * @param tableName the table's name in the database
     * @return whether the table was recorded
     */
    public synchronized boolean removeTable(String tableName) {
        return tables.remove(tableName) != null;
    }

    /** The recorded tables, table name to display name, in the order they were added. A copy, safe to iterate. */
    public synchronized Map<String, String> tables() {
        return new LinkedHashMap<>(tables);
    }

    /** Whether {@link #close()} has been called. */
    public boolean isClosed() {
        return closed;
    }

    /**
     * Destroys the database and deletes the temporary directory. Safe to call more than once.
     *
     * @throws IllegalStateException if any cleanup step failed; every step is still attempted first
     */
    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;

        Exception failure = null;

        // Closing an in-memory DuckDB connection destroys the database and all its data.
        try {
            connection.close();
        } catch (SQLException e) {
            failure = e;
        }

        try {
            deleteRecursively(tempDirectory);
        } catch (IOException e) {
            if (failure == null) {
                failure = e;
            } else {
                failure.addSuppressed(e);
            }
        }

        if (failure != null) {
            throw new IllegalStateException("failed to close session database", failure);
        }
    }

    private static void deleteRecursively(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        List<Path> paths;
        try (Stream<Path> walk = Files.walk(directory)) {
            // Deepest paths first, so files are deleted before the folders that contain them.
            paths = walk.sorted(Comparator.reverseOrder()).toList();
        }
        for (Path path : paths) {
            Files.deleteIfExists(path);
        }
    }
}
