package dev.fileloft.app.api.v1;

import dev.fileloft.app.files.FileImportService;
import dev.fileloft.tables.csv.LoadedTable;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Uploads files into a session. Each uploaded file becomes a table.
 *
 * <p>Errors (unknown session, unsupported or unreadable files, files over the size limit) are
 * returned as problem details by {@code ApiExceptionHandler}.
 */
@Tag(name = "Files", description = "Upload files into a session.")
@RestController
@RequestMapping("/api/v1/sessions/{sessionId}/files")
public final class FileController {

    private final FileImportService service;

    FileController(FileImportService service) {
        this.service = service;
    }

    /**
     * Loads an uploaded CSV file into the session as a new table.
     *
     * @param sessionId the session to load into
     * @param file the multipart part named {@code file}
     * @return 201 Created with the new table's location and details
     * @throws IOException if the upload cannot be read
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TableResponse> upload(@PathVariable String sessionId, @RequestPart("file") MultipartFile file)
            throws IOException {
        try (InputStream in = file.getInputStream()) {
            LoadedTable table = service.importCsv(sessionId, file.getOriginalFilename(), in);
            URI location = URI.create("/api/v1/sessions/" + sessionId + "/tables/" + table.tableName());
            return ResponseEntity.created(location).body(TableResponse.from(table));
        }
    }
}
