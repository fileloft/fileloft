package dev.fileloft.app.api.v1;

import dev.fileloft.tables.csv.LoadedTable;
import java.util.List;

/**
 * A table in API responses, returned after a file is loaded and when listing a session's tables.
 *
 * @param tableName the table's name, used in API paths such as {@code /tables/{tableName}/rows}
 * @param displayName the original file name, shown to the user
 * @param rowCount the number of data rows, not counting the header
 * @param columns the columns in file order
 */
public record TableResponse(String tableName, String displayName, long rowCount, List<ColumnResponse> columns) {

    /** Converts a loaded table to its API form. */
    static TableResponse from(LoadedTable table) {
        List<ColumnResponse> columns =
                table.columns().stream().map(ColumnResponse::from).toList();
        return new TableResponse(table.tableName(), table.displayName(), table.rowCount(), columns);
    }
}
