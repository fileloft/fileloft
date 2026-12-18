package dev.fileloft.tables.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SessionDatabaseTests {

    private static final long LIMIT_64_MIB = 64L * 1024 * 1024;

    @Test
    void opensAnInMemoryDatabase() throws Exception {
        try (SessionDatabase db = SessionDatabase.open(LIMIT_64_MIB)) {
            assertThat(queryForString(db.connection(), "SELECT 42")).isEqualTo("42");
            assertThat(db.isClosed()).isFalse();
        }
    }

    @Test
    void appliesSafetySettings() throws Exception {
        try (SessionDatabase db = SessionDatabase.open(LIMIT_64_MIB)) {
            Connection connection = db.connection();

            // DuckDB reports the limit in its own format, e.g. "64.0 MiB".
            assertThat(queryForString(connection, "SELECT current_setting('memory_limit')"))
                    .contains("64");
            assertThat(queryForString(connection, "SELECT current_setting('autoinstall_known_extensions')"))
                    .isEqualToIgnoringCase("false");
            assertThat(queryForString(connection, "SELECT current_setting('autoload_known_extensions')"))
                    .isEqualToIgnoringCase("false");
            // Compare by folder name: the OS may report the temp location through a different prefix.
            assertThat(queryForString(connection, "SELECT current_setting('temp_directory')"))
                    .contains(db.tempDirectory().getFileName().toString());
        }
    }

    @Test
    void sessionsAreIsolated() throws Exception {
        try (SessionDatabase first = SessionDatabase.open(LIMIT_64_MIB);
                SessionDatabase second = SessionDatabase.open(LIMIT_64_MIB)) {
            execute(first.connection(), "CREATE TABLE items AS SELECT 1 AS id");

            String countInSecond = queryForString(
                    second.connection(), "SELECT count(*) FROM information_schema.tables WHERE table_name = 'items'");

            assertThat(countInSecond).isEqualTo("0");
            assertThat(first.tempDirectory()).isNotEqualTo(second.tempDirectory());
        }
    }

    @Test
    void closeDestroysDatabaseAndDeletesTempDirectory() throws Exception {
        SessionDatabase db = SessionDatabase.open(LIMIT_64_MIB);
        Connection connection = db.connection();
        Path tempDirectory = db.tempDirectory();
        execute(connection, "CREATE TABLE items AS SELECT 1 AS id");
        assertThat(tempDirectory).exists();

        db.close();

        assertThat(db.isClosed()).isTrue();
        assertThat(connection.isClosed()).isTrue();
        assertThat(Files.exists(tempDirectory)).isFalse();
    }

    @Test
    void closeIsIdempotent() throws Exception {
        SessionDatabase db = SessionDatabase.open(LIMIT_64_MIB);
        db.close();

        assertThatCode(db::close).doesNotThrowAnyException();
    }

    @Test
    void rejectsTinyMemoryLimit() {
        assertThatThrownBy(() -> SessionDatabase.open(1000))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("1 MiB");
    }

    private static String queryForString(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            assertThat(result.next()).isTrue();
            return result.getString(1);
        }
    }

    private static void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    @Test
    void remembersTablesInTheOrderTheyWereAdded() throws Exception {
        try (SessionDatabase db = SessionDatabase.open(64L * 1024 * 1024)) {
            db.addTable("sales", "Sales Q1.csv");
            db.addTable("people", "people.csv");

            assertThat(db.tables())
                    .containsExactly(Map.entry("sales", "Sales Q1.csv"), Map.entry("people", "people.csv"));
        }
    }

    @Test
    void forgetsRemovedTables() throws Exception {
        try (SessionDatabase db = SessionDatabase.open(64L * 1024 * 1024)) {
            db.addTable("sales", "Sales Q1.csv");

            assertThat(db.removeTable("sales")).isTrue();
            assertThat(db.removeTable("sales")).isFalse();
            assertThat(db.tables()).isEmpty();
        }
    }

    @Test
    void tablesIsACopy() throws Exception {
        try (SessionDatabase db = SessionDatabase.open(64L * 1024 * 1024)) {
            db.addTable("sales", "Sales Q1.csv");

            db.tables().clear();

            assertThat(db.tables()).hasSize(1);
        }
    }
}
