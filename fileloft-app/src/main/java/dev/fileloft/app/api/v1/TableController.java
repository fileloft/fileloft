package dev.fileloft.app.api.v1;

import dev.fileloft.app.tables.TableService;
import dev.fileloft.tables.rows.RowReader;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reads tables in a session.
 *
 * <p>Invalid paging parameters are rejected with 400 before the controller runs, because Spring validates the
 * {@code @Min} and {@code @Max} constraints on the parameters.
 */
@Tag(name = "Tables", description = "Read loaded tables.")
@RestController
@RequestMapping("/api/v1/sessions/{sessionId}/tables")
public final class TableController {

    private final TableService service;

    TableController(TableService service) {
        this.service = service;
    }

    /**
     * Returns one page of a table's rows, in file order.
     *
     * @param sessionId the session that holds the table
     * @param tableName the table's name, as returned when the file was uploaded
     * @param offset the index of the first row, counting from 0
     * @param limit the most rows to return, from 1 to 1000
     * @return the page of rows
     */
    @GetMapping("/{tableName}/rows")
    public RowsResponse rows(
            @PathVariable String sessionId,
            @PathVariable String tableName,
            @RequestParam(defaultValue = "0") @Min(0) long offset,
            @RequestParam(defaultValue = "100") @Min(1) @Max(RowReader.MAX_LIMIT) int limit) {
        return RowsResponse.from(service.rows(sessionId, tableName, offset, limit));
    }
}
