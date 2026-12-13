package dev.fileloft.app.api.v1;

import dev.fileloft.tables.rows.RowPage;
import java.util.List;

/**
 * One page of a table's rows in API responses.
 *
 * @param columns the column names in file order
 * @param rows the rows on this page, one value per column; {@code null} for an empty cell
 * @param offset the index of the first row on this page, counting from 0
 * @param limit the most rows the page was asked for
 * @param totalRows the number of rows in the whole table
 */
public record RowsResponse(List<String> columns, List<List<String>> rows, long offset, int limit, long totalRows) {

    /** Converts a page of rows to its API form. */
    static RowsResponse from(RowPage page) {
        return new RowsResponse(page.columns(), page.rows(), page.offset(), page.limit(), page.totalRows());
    }
}
