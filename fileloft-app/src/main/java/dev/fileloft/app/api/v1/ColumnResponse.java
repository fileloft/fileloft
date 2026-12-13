package dev.fileloft.app.api.v1;

import dev.fileloft.tables.csv.Column;

/**
 * One column of a table in API responses.
 *
 * @param name the column name exactly as it appears in the file
 * @param type the database type, for example {@code VARCHAR}
 */
public record ColumnResponse(String name, String type) {

    /** Converts a loaded column to its API form. */
    static ColumnResponse from(Column column) {
        return new ColumnResponse(column.name(), column.type());
    }
}
