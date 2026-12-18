package dev.fileloft.app.files;

import dev.fileloft.app.session.SessionRegistry;
import dev.fileloft.formats.text.DetectedEncoding;
import dev.fileloft.formats.text.EncodingDetector;
import dev.fileloft.formats.text.TextTranscoder;
import dev.fileloft.tables.csv.CsvLoader;
import dev.fileloft.tables.csv.LoadedTable;
import dev.fileloft.tables.session.SessionDatabase;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Imports uploaded files into a session: saves the upload to a temporary file, checks and
 * converts its encoding, loads it into the session's database, and always deletes the temporary
 * files.
 *
 * <p>Only CSV is supported for now. File names and content are never logged.
 */
@Service
public final class FileImportService {

    private static final Logger log = LoggerFactory.getLogger(FileImportService.class);

    private final SessionRegistry registry;
    private final CsvLoader loader = new CsvLoader();

    public FileImportService(SessionRegistry registry) {
        this.registry = registry;
    }

    /**
     * Loads a CSV upload into a session as a new table.
     *
     * @param sessionId the session to load into
     * @param fileName the name the client sent, possibly with a path in front of it
     * @param content the file's bytes; read to the end but not closed
     * @return the loaded table
     * @throws dev.fileloft.app.session.SessionNotFoundException if the session does not exist
     * @throws UnsupportedFormatException if the file is not a CSV
     * @throws EmptyFileException if the file has no content
     * @throws dev.fileloft.formats.text.NotTextException if the file looks binary
     * @throws UnreadableFileException if the file cannot be decoded or parsed as CSV
     */
    public LoadedTable importCsv(String sessionId, String fileName, InputStream content) {
        Objects.requireNonNull(content, "content");
        SessionDatabase db = registry.find(sessionId);
        String name = requireCsv(fileName);

        Path raw = null;
        Path utf8 = null;
        try {
            raw = Files.createTempFile(db.tempDirectory(), "upload-", ".csv");
            Files.copy(content, raw, StandardCopyOption.REPLACE_EXISTING);
            if (Files.size(raw) == 0) {
                throw new EmptyFileException();
            }

            DetectedEncoding encoding;
            try (InputStream in = Files.newInputStream(raw)) {
                encoding = EncodingDetector.detect(in);
            }

            Path csv = raw;
            if (!encoding.isPlainUtf8()) {
                utf8 = Files.createTempFile(db.tempDirectory(), "upload-utf8-", ".csv");
                TextTranscoder.toUtf8(raw, encoding, utf8);
                csv = utf8;
            }

            // One load at a time per session: the connection is not thread-safe, and two loads
            // could otherwise pick the same free table name.
            synchronized (db) {
                LoadedTable table = loader.load(db.connection(), csv, name);
                db.addTable(table.tableName(), table.displayName());
                return table;
            }
        } catch (CharacterCodingException e) {
            throw new UnreadableFileException("The file has characters that are not valid in its encoding", e);
        } catch (SQLException e) {
            throw new UnreadableFileException("The file could not be read as CSV", e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            deleteQuietly(raw);
            deleteQuietly(utf8);
        }
    }

    /** Strips any path the client sent and checks the extension; returns the bare file name. */
    private static String requireCsv(String fileName) {
        if (fileName == null) {
            throw new UnsupportedFormatException("Only CSV files are supported for now");
        }
        int slash = Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\'));
        String name = fileName.substring(slash + 1);
        if (name.isBlank() || !name.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new UnsupportedFormatException("Only CSV files are supported for now");
        }
        return name;
    }

    private static void deleteQuietly(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            // The session's temp folder is deleted with the session, so this is only a delay.
            log.warn("Could not delete a temporary upload file", e);
        }
    }
}
