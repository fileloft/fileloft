package dev.fileloft.tables.csv;

import java.util.Objects;

/**
 * One column of a loaded table, as the database stores it.
 *
 * @param name the column name exactly as it appears in the file, which may contain spaces or
 *     symbols; always pass it through {@code SqlIdentifiers.quote} before using it in SQL
 * @param type the database type, for example {@code VARCHAR}, {@code BIGINT} or {@code DATE}
 */
public record Column(String name, String type) {
    public Column {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
    }
}
