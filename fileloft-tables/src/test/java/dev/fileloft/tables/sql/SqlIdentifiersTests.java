package dev.fileloft.tables.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.fileloft.tables.session.SessionDatabase;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SqlIdentifiersTests {

    private static final long LIMIT_64_MIB = 64L * 1024 * 1024;

    @Test
    void quotesSimpleName() {
        assertThat(SqlIdentifiers.quote("sales")).isEqualTo("\"sales\"");
    }

    @Test
    void keepsSpacesAndCase() {
        assertThat(SqlIdentifiers.quote("Sales Q1")).isEqualTo("\"Sales Q1\"");
    }

    @Test
    void doublesEmbeddedQuotes() {
        assertThat(SqlIdentifiers.quote("my\"table")).isEqualTo("\"my\"\"table\"");
    }

    @Test
    void neutralisesInjectionAttempt() {
        assertThat(SqlIdentifiers.quote("x\"; DROP TABLE y; --")).isEqualTo("\"x\"\"; DROP TABLE y; --\"");
    }

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> SqlIdentifiers.quote(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsBlank() {
        assertThatThrownBy(() -> SqlIdentifiers.quote("  ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SqlIdentifiers.quote("")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNulCharacter() {
        assertThatThrownBy(() -> SqlIdentifiers.quote("a\0b")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void errorMessagesDoNotContainTheIdentifier() {
        assertThatThrownBy(() -> SqlIdentifiers.quote("secret\0name")).message().doesNotContain("secret");
    }

    @Test
    void quotedNameWorksInDuckDb() throws Exception {
        String table = SqlIdentifiers.quote("my\"weird; table");
        try (SessionDatabase db = SessionDatabase.open(LIMIT_64_MIB);
                Statement statement = db.connection().createStatement()) {
            statement.execute("CREATE TABLE " + table + " (id INTEGER)");
            statement.execute("INSERT INTO " + table + " VALUES (42)");

            try (ResultSet rows = statement.executeQuery("SELECT id FROM " + table)) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt("id")).isEqualTo(42);
            }
            assertThat(tableNames(db.connection())).containsExactly("my\"weird; table");
        }
    }

    @Test
    void tableNameDropsExtension() {
        assertThat(SqlIdentifiers.tableNameFor("sales.csv")).isEqualTo("sales");
    }

    @Test
    void tableNameCleansSpacesAndSymbols() {
        assertThat(SqlIdentifiers.tableNameFor("Sales Q1 (final).csv")).isEqualTo("sales_q1_final");
    }

    @Test
    void tableNameDropsOnlyTheLastExtension() {
        assertThat(SqlIdentifiers.tableNameFor("data.backup.csv")).isEqualTo("data_backup");
    }

    @Test
    void tableNamePrefixesLeadingDigit() {
        assertThat(SqlIdentifiers.tableNameFor("2024 report.csv")).isEqualTo("t_2024_report");
    }

    @Test
    void tableNameFallsBackWhenNothingIsLeft() {
        assertThat(SqlIdentifiers.tableNameFor(".csv")).isEqualTo("table");
        assertThat(SqlIdentifiers.tableNameFor("(((.csv")).isEqualTo("table");
    }

    @Test
    void tableNameReplacesNonAsciiLetters() {
        assertThat(SqlIdentifiers.tableNameFor("résumé.csv")).isEqualTo("r_sum");
    }

    @Test
    void tableNameKeepsNameWithoutExtension() {
        assertThat(SqlIdentifiers.tableNameFor("noextension")).isEqualTo("noextension");
    }

    @Test
    void tableNameIsCappedAt63Characters() {
        assertThat(SqlIdentifiers.tableNameFor("a".repeat(100) + ".csv")).hasSize(63);
    }

    @Test
    void tableNameNeverEndsWithUnderscoreAfterCutting() {
        // The cut at 63 characters lands right after an underscore.
        String name = SqlIdentifiers.tableNameFor("ab_".repeat(40) + ".csv");

        assertThat(name).hasSizeLessThanOrEqualTo(63).doesNotEndWith("_");
    }

    @Test
    void tableNameRejectsNull() {
        assertThatThrownBy(() -> SqlIdentifiers.tableNameFor(null)).isInstanceOf(NullPointerException.class);
    }

    private static List<String> tableNames(Connection connection) throws Exception {
        List<String> names = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT table_name FROM information_schema.tables")) {
            while (rows.next()) {
                names.add(rows.getString(1));
            }
        }
        return names;
    }
}
