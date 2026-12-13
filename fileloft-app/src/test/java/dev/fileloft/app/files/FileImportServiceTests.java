package dev.fileloft.app.files;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.fileloft.app.config.FileloftProperties;
import dev.fileloft.app.session.SessionNotFoundException;
import dev.fileloft.app.session.SessionRegistry;
import dev.fileloft.formats.text.EncodingDetector;
import dev.fileloft.formats.text.NotTextException;
import dev.fileloft.tables.csv.Column;
import dev.fileloft.tables.csv.LoadedTable;
import dev.fileloft.tables.sql.SqlIdentifiers;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

class FileImportServiceTests {

    private SessionRegistry registry;
    private FileImportService service;
    private String sessionId;

    @BeforeEach
    void setUp() {
        FileloftProperties properties = new FileloftProperties(
                new FileloftProperties.Upload(DataSize.ofMegabytes(10)),
                new FileloftProperties.Session(Duration.ofMinutes(30)),
                new FileloftProperties.Duckdb(DataSize.ofMegabytes(64)));
        registry = new SessionRegistry(properties);
        service = new FileImportService(registry);
        sessionId = registry.create();
    }

    @AfterEach
    void tearDown() {
        registry.close();
    }

    @Test
    void importsCsv() {
        LoadedTable table = service.importCsv(sessionId, "people.csv", stream("name,age\nMeera,34\n"));

        assertThat(table.tableName()).isEqualTo("people");
        assertThat(table.displayName()).isEqualTo("people.csv");
        assertThat(table.rowCount()).isEqualTo(1);
        assertThat(table.columns()).extracting(Column::name).containsExactly("name", "age");
    }

    @Test
    void convertsWindows1252Upload() throws Exception {
        byte[] content = "name,age\ncafé,34\n".getBytes(Charset.forName("windows-1252"));

        LoadedTable table = service.importCsv(sessionId, "menu.csv", new ByteArrayInputStream(content));

        assertThat(firstValue(table, "name")).isEqualTo("café");
    }

    @Test
    void acceptsUppercaseExtension() {
        LoadedTable table = service.importCsv(sessionId, "REPORT.CSV", stream("name,age\nMeera,34\n"));

        assertThat(table.tableName()).isEqualTo("report");
    }

    @Test
    void stripsClientPath() {
        LoadedTable windows = service.importCsv(sessionId, "C:\\Users\\me\\sales.csv", stream("name,age\nMeera,34\n"));
        LoadedTable unix = service.importCsv(sessionId, "/home/me/stock.csv", stream("name,age\nMeera,34\n"));

        assertThat(windows.displayName()).isEqualTo("sales.csv");
        assertThat(unix.displayName()).isEqualTo("stock.csv");
    }

    @Test
    void rejectsNonCsvName() {
        assertThatThrownBy(() -> service.importCsv(sessionId, "photo.png", stream("a,b\n1,2\n")))
                .isInstanceOf(UnsupportedFormatException.class);
    }

    @Test
    void rejectsMissingName() {
        assertThatThrownBy(() -> service.importCsv(sessionId, null, stream("a,b\n1,2\n")))
                .isInstanceOf(UnsupportedFormatException.class);
    }

    @Test
    void rejectsEmptyFile() {
        assertThatThrownBy(() -> service.importCsv(sessionId, "empty.csv", new ByteArrayInputStream(new byte[0])))
                .isInstanceOf(EmptyFileException.class);
    }

    @Test
    void rejectsBinaryFile() {
        byte[] binary = {'P', 'K', 3, 4, 0, 0, 'x'};

        assertThatThrownBy(() -> service.importCsv(sessionId, "fake.csv", new ByteArrayInputStream(binary)))
                .isInstanceOf(NotTextException.class);
    }

    @Test
    void rejectsInvalidBytesAfterTheSample() {
        assertThatThrownBy(() -> service.importCsv(sessionId, "broken.csv", new ByteArrayInputStream(invalidUtf8())))
                .isInstanceOf(UnreadableFileException.class);
    }

    @Test
    void rejectsUnknownSession() {
        assertThatThrownBy(() -> service.importCsv("no-such-session", "people.csv", stream("a,b\n1,2\n")))
                .isInstanceOf(SessionNotFoundException.class);
    }

    @Test
    void deletesTemporaryFiles() throws Exception {
        service.importCsv(sessionId, "people.csv", stream("name,age\nMeera,34\n"));
        service.importCsv(
                sessionId,
                "menu.csv",
                new ByteArrayInputStream("name,age\ncafé,34\n".getBytes(Charset.forName("windows-1252"))));
        assertThatThrownBy(() -> service.importCsv(sessionId, "broken.csv", new ByteArrayInputStream(invalidUtf8())))
                .isInstanceOf(UnreadableFileException.class);

        assertThat(uploadFiles(registry.find(sessionId).tempDirectory())).isEmpty();
    }

    private static InputStream stream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    /** Valid UTF-8 for well past the detector's sample, then one byte that is not valid UTF-8. */
    private static byte[] invalidUtf8() {
        byte[] valid = "a,b\n".repeat(EncodingDetector.SAMPLE_SIZE).getBytes(StandardCharsets.UTF_8);
        byte[] result = Arrays.copyOf(valid, valid.length + 3);
        result[valid.length] = (byte) 0xE9;
        result[valid.length + 1] = ',';
        result[valid.length + 2] = 'x';
        return result;
    }

    private String firstValue(LoadedTable table, String column) throws Exception {
        String sql = "SELECT " + SqlIdentifiers.quote(column) + " FROM " + SqlIdentifiers.quote(table.tableName());
        try (Statement statement = registry.find(sessionId).connection().createStatement();
                ResultSet rows = statement.executeQuery(sql)) {
            assertThat(rows.next()).isTrue();
            return rows.getString(1);
        }
    }

    private static List<Path> uploadFiles(Path dir) throws Exception {
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(f -> f.getFileName().toString().startsWith("upload-"))
                    .toList();
        }
    }
}
