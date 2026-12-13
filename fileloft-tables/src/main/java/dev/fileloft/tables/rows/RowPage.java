package dev.fileloft.tables.rows;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * One page of a table's rows.
 *
 * @param columns the column names in file order
 * @param rows the rows on this page, each with one value per column; a value is {@code null} when the cell is
 *     empty
 * @param offset the index of the first row on this page, counting from 0
 * @param limit the most rows this page was asked for; {@code rows} can hold fewer at the end of the table
 * @param totalRows the number of rows in the whole table
 */
public record RowPage(List<String> columns, List<List<String>> rows, long offset, int limit, long totalRows) {

    public RowPage {
        Objects.requireNonNull(columns, "columns");
        Objects.requireNonNull(rows, "rows");
        if (offset < 0) {
            throw new IllegalArgumentException("offset must not be negative");
        }
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be at least 1");
        }
        if (totalRows < 0) {
            throw new IllegalArgumentException("totalRows must not be negative");
        }
        columns = List.copyOf(columns);
        // Copy each row too, keeping null cells (List.copyOf would reject them).
        rows = rows.stream()
                .map(row -> Collections.unmodifiableList(new ArrayList<>(row)))
                .toList();
    }
}
