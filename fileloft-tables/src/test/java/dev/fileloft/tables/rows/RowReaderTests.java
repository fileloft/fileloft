package dev.fileloft.tables.rows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.fileloft.tables.csv.CsvLoader;
import dev.fileloft.tables.session.SessionDatabase;
import dev.fileloft.tables.sql.SqlIdentifiers;
import java.nio.file.Path;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RowReaderTests {

    private static final long LIMIT_64_MIB = 64L * 1024 * 1024;

    private final RowReader reader = new RowReader();
    private SessionDatabase db;

    @BeforeEach
    void openDatabase() throws Exception {
        db = SessionDatabase.open(LIMIT_64_MIB);
        // people.csv: Meera Nair, Arjun Rao, Sana Qureshi, in that order.
        new CsvLoader().load(db.connection(), csv("people.csv"), "people.csv");
    }

    @AfterEach
    void closeDatabase() {
        db.close();
    }

    @Test
    void readsFirstPageInFileOrder() throws Exception {
        RowPage page = reader.read(db.connection(), "people", 0, 2);

        assertThat(page.columns()).containsExactly("name", "age", "city");
        assertThat(page.rows())
                .containsExactly(List.of("Meera Nair", "34", "Kochi"), List.of("Arjun Rao", "29", "Pune"));
        assertThat(page.offset()).isZero();
        assertThat(page.limit()).isEqualTo(2);
        assertThat(page.totalRows()).isEqualTo(3);
    }

    @Test
    void readsLaterPage() throws Exception {
        RowPage page = reader.read(db.connection(), "people", 2, 2);

        assertThat(page.rows()).containsExactly(List.of("Sana Qureshi", "41", "Hyderabad"));
        assertThat(page.totalRows()).isEqualTo(3);
    }

    @Test
    void returnsEmptyPagePastTheEnd() throws Exception {
        RowPage page = reader.read(db.connection(), "people", 10, 5);

        assertThat(page.rows()).isEmpty();
        assertThat(page.columns()).containsExactly("name", "age", "city");
        assertThat(page.totalRows()).isEqualTo(3);
    }

    @Test
    void keepsEmptyCellsAsNull() throws Exception {
        new CsvLoader().load(db.connection(), csv("blanks.csv"), "blanks.csv");

        RowPage page = reader.read(db.connection(), "blanks", 0, 10);

        assertThat(page.rows().get(0)).containsExactly("Meera Nair", "34", null);
        assertThat(page.rows().get(1)).containsExactly("Arjun Rao", "29", "Pune");
    }

    @Test
    void pageCannotBeChanged() throws Exception {
        RowPage page = reader.read(db.connection(), "people", 0, 2);

        assertThatThrownBy(() -> page.rows().get(0).set(0, "changed"))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> page.rows().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rowPageCopiesItsInput() {
        List<String> row = new ArrayList<>(Arrays.asList("a", null));
        List<List<String>> rows = new ArrayList<>(List.of(row));

        RowPage page = new RowPage(List.of("x", "y"), rows, 0, 10, 1);
        row.set(0, "changed");
        rows.clear();

        assertThat(page.rows()).containsExactly(Arrays.asList("a", null));
    }

    @Test
    void rejectsOutOfRangeArguments() {
        assertThatThrownBy(() -> reader.read(db.connection(), "people", -1, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> reader.read(db.connection(), "people", 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> reader.read(db.connection(), "people", 0, RowReader.MAX_LIMIT + 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsUnknownTable() {
        assertThatThrownBy(() -> reader.read(db.connection(), "missing", 0, 10))
                .isInstanceOf(TableNotFoundException.class)
                .hasMessage("Table not found");
    }

    @Test
    void readsTableWithAwkwardName() throws Exception {
        String name = "my\"weird; table";
        try (Statement statement = db.connection().createStatement()) {
            statement.execute("CREATE TABLE " + SqlIdentifiers.quote(name) + " AS SELECT 42 AS id");
        }

        RowPage page = reader.read(db.connection(), name, 0, 10);

        assertThat(page.rows()).containsExactly(List.of("42"));
    }

    private static Path csv(String name) throws Exception {
        var url = RowReaderTests.class.getResource("/csv/" + name);
        if (url == null) {
            throw new IllegalStateException("Missing test file: " + name);
        }
        return Path.of(url.toURI());
    }
}
