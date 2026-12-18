package dev.fileloft.tables.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.fileloft.tables.csv.Column;
import dev.fileloft.tables.csv.CsvLoader;
import dev.fileloft.tables.csv.LoadedTable;
import dev.fileloft.tables.rows.TableNotFoundException;
import dev.fileloft.tables.session.SessionDatabase;
import java.nio.file.Path;
import java.sql.Statement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TableCatalogTests {

    private static final long LIMIT_64_MIB = 64L * 1024 * 1024;

    private final TableCatalog catalog = new TableCatalog();
    private SessionDatabase db;

    @BeforeEach
    void openDatabase() throws Exception {
        db = SessionDatabase.open(LIMIT_64_MIB);
        // people.csv: name, age, city; three rows.
        new CsvLoader().load(db.connection(), csv("people.csv"), "people.csv");
    }

    @AfterEach
    void closeDatabase() {
        db.close();
    }

    @Test
    void findsTablesByExactName() throws Exception {
        assertThat(catalog.exists(db.connection(), "people")).isTrue();
        assertThat(catalog.exists(db.connection(), "PEOPLE")).isFalse();
        assertThat(catalog.exists(db.connection(), "missing")).isFalse();
    }

    @Test
    void describesRowCountAndColumnsInOrder() throws Exception {
        LoadedTable table = catalog.describe(db.connection(), "people", "People export.csv");

        assertThat(table.tableName()).isEqualTo("people");
        assertThat(table.displayName()).isEqualTo("People export.csv");
        assertThat(table.rowCount()).isEqualTo(3);
        assertThat(table.columns()).extracting(Column::name).containsExactly("name", "age", "city");
    }

    @Test
    void describingAMissingTableFails() {
        assertThatThrownBy(() -> catalog.describe(db.connection(), "missing", "missing.csv"))
                .isInstanceOf(TableNotFoundException.class)
                .hasMessage("Table not found");
    }

    @Test
    void dropsATable() throws Exception {
        catalog.drop(db.connection(), "people");

        assertThat(catalog.exists(db.connection(), "people")).isFalse();
    }

    @Test
    void droppingAMissingTableFails() {
        assertThatThrownBy(() -> catalog.drop(db.connection(), "missing")).isInstanceOf(TableNotFoundException.class);
    }

    @Test
    void dropsOnlyTheNamedTableEvenWithQuotesInTheName() throws Exception {
        try (Statement statement = db.connection().createStatement()) {
            statement.execute("CREATE TABLE \"odd\"\"name\" AS SELECT 1 AS a");
        }

        catalog.drop(db.connection(), "odd\"name");

        assertThat(catalog.exists(db.connection(), "odd\"name")).isFalse();
        assertThat(catalog.exists(db.connection(), "people")).isTrue();
    }

    private static Path csv(String name) throws Exception {
        return Path.of(TableCatalogTests.class.getResource("/csv/" + name).toURI());
    }
}
