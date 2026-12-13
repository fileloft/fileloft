package dev.fileloft.tables.csv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.fileloft.tables.session.SessionDatabase;
import dev.fileloft.tables.sql.SqlIdentifiers;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CsvLoaderTests {

    private static final long LIMIT_64_MIB = 64L * 1024 * 1024;

    private final CsvLoader loader = new CsvLoader();
    private SessionDatabase db;

    @BeforeEach
    void openDatabase() throws Exception {
        db = SessionDatabase.open(LIMIT_64_MIB);
    }

    @AfterEach
    void closeDatabase() throws Exception {
        db.close();
    }

    @Test
    void loadsCommaSeparatedFile() throws Exception {
        LoadedTable table = loader.load(db.connection(), csv("people.csv"), "people.csv");

        assertThat(table.tableName()).isEqualTo("people");
        assertThat(table.displayName()).isEqualTo("people.csv");
        assertThat(table.rowCount()).isEqualTo(3);
        assertThat(table.columns()).extracting(Column::name).containsExactly("name", "age", "city");
    }

    @Test
    void detectsSemicolonDelimiter() throws Exception {
        LoadedTable table = loader.load(db.connection(), csv("semicolon.csv"), "semicolon.csv");

        assertThat(table.columns()).extracting(Column::name).containsExactly("name", "age", "city");
        assertThat(table.rowCount()).isEqualTo(3);
    }

    @Test
    void handlesQuotedCommasAndLineBreaks() throws Exception {
        LoadedTable table = loader.load(db.connection(), csv("quoted.csv"), "quoted.csv");

        assertThat(table.rowCount()).isEqualTo(2);
        assertThat(column(table, "name")).containsExactly("Rao, Arjun", "Priya Shah");
        assertThat(column(table, "note")).containsExactly("line one\nline two", "plain");
    }

    @Test
    void keepsLeadingZeros() throws Exception {
        LoadedTable table = loader.load(db.connection(), csv("ids.csv"), "ids.csv");

        assertThat(column(table, "order_id")).containsExactly("0007841", "0003317");
        assertThat(column(table, "amount")).containsExactly("48900.00", "31450.00");
    }

    @Test
    void loadsAllColumnsAsText() throws Exception {
        LoadedTable table = loader.load(db.connection(), csv("people.csv"), "people.csv");

        assertThat(table.columns()).extracting(Column::type).containsOnly("VARCHAR");
    }

    @Test
    void loadsHeaderOnlyFile() throws Exception {
        LoadedTable table = loader.load(db.connection(), csv("header-only.csv"), "header-only.csv");

        assertThat(table.rowCount()).isZero();
        assertThat(table.columns()).extracting(Column::name).containsExactly("name", "age");
    }

    @Test
    void usesDisplayNameForTableName() throws Exception {
        LoadedTable table = loader.load(db.connection(), csv("people.csv"), "Sales Q1 (final).csv");

        assertThat(table.tableName()).isEqualTo("sales_q1_final");
        assertThat(table.displayName()).isEqualTo("Sales Q1 (final).csv");
    }

    @Test
    void addsSuffixForDuplicateNames() throws Exception {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            names.add(loader.load(db.connection(), csv("people.csv"), "people.csv")
                    .tableName());
        }

        assertThat(names).containsExactly("people", "people_2", "people_3");
    }

    @Test
    void keepsLongNamesWithinLimitWhenSuffixed() throws Exception {
        // A different letter per length, so the two rounds' shortened stems can't collide.
        for (int baseLength : new int[] {62, 63}) {
            String letter = baseLength == 62 ? "a" : "b";
            String displayName = letter.repeat(baseLength) + ".csv";
            List<String> names = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                names.add(loader.load(db.connection(), csv("people.csv"), displayName)
                        .tableName());
            }

            assertThat(names).doesNotHaveDuplicates();
            assertThat(names).allSatisfy(name -> assertThat(name).hasSizeLessThanOrEqualTo(SqlIdentifiers.MAX_LENGTH));
            assertThat(names.get(1)).endsWith("_2");
            assertThat(names.get(2)).endsWith("_3");
        }
    }

    @Test
    void rejectsMissingFile() {
        Path missing = Path.of("does-not-exist.csv");

        assertThatThrownBy(() -> loader.load(db.connection(), missing, "missing.csv"))
                .isInstanceOf(SQLException.class);
    }

    private static Path csv(String name) throws Exception {
        var url = CsvLoaderTests.class.getResource("/csv/" + name);
        if (url == null) {
            throw new IllegalStateException("Missing test file: " + name);
        }
        return Path.of(url.toURI());
    }

    private List<String> column(LoadedTable table, String column) throws SQLException {
        String sql = "SELECT " + SqlIdentifiers.quote(column) + " FROM " + SqlIdentifiers.quote(table.tableName())
                + " ORDER BY rowid";
        List<String> values = new ArrayList<>();
        Connection connection = db.connection();
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                values.add(rows.getString(1));
            }
        }
        return values;
    }
}
