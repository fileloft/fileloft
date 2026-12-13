package dev.fileloft.tables.csv;

import java.util.List;
import java.util.Objects;

/**
 * A file that has been loaded into a session's database as a table.
 *
 * @param tableName the table's name in the database, for example {@code sales_q1_final}; always
 *     pass it through {@code SqlIdentifiers.quote} before using it in SQL
 * @param displayName the original file name shown to the user, for example
 *     {@code Sales Q1 (final).csv}
 * @param rowCount the number of data rows, not counting the header; 0 for a header-only file
 * @param columns the table's columns in file order; an unmodifiable copy
 */
public record LoadedTable(String tableName, String displayName, long rowCount, List<Column> columns) {
    public LoadedTable {
        Objects.requireNonNull(tableName, "tableName");
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(columns, "columns");
        if (rowCount < 0) {
            throw new IllegalArgumentException("rowCount must not be negative");
        }
        columns = List.copyOf(columns);
    }
}
