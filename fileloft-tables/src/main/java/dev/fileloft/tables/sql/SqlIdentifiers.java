package dev.fileloft.tables.sql;

import java.util.Locale;
import java.util.Objects;

/**
 * Quotes SQL identifiers, such as table and column names, so they are safe to put in SQL text.
 *
 * <p>Identifiers cannot be bound as {@code ?} parameters, so every identifier written into SQL
 * must go through {@link #quote(String)}.
 */
public final class SqlIdentifiers {

    /** The longest table name {@link #tableNameFor(String)} returns, and the limit for suffixed names. */
    public static final int MAX_LENGTH = 63;

    private SqlIdentifiers() {
        // static helpers only
    }

    /**
     * Wraps an identifier in double quotes and doubles any double quotes inside it, so the
     * database reads the whole value as one name.
     *
     * @param identifier the table or column name, exactly as it should appear
     * @return the quoted identifier, for example {@code "my""table"} for {@code my"table}
     * @throws NullPointerException if {@code identifier} is null
     * @throws IllegalArgumentException if {@code identifier} is blank or contains a NUL character
     */
    public static String quote(String identifier) {
        Objects.requireNonNull(identifier, "identifier");
        if (identifier.isBlank()) {
            throw new IllegalArgumentException("Identifier must not be blank");
        }
        if (identifier.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Identifier must not contain a NUL character");
        }
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    /**
     * Turns a file name into a clean table name: lowercase letters, digits and underscores only.
     * For example {@code Sales Q1 (final).csv} becomes {@code sales_q1_final}.
     *
     * <p>The result is readable, not unique. Callers that need a unique name add a suffix.
     *
     * @param fileName the uploaded file's name, with or without an extension
     * @return a table name of at most 63 characters, never empty
     * @throws NullPointerException if {@code fileName} is null
     */
    public static String tableNameFor(String fileName) {
        Objects.requireNonNull(fileName, "fileName");

        int dot = fileName.lastIndexOf('.');
        String name = dot >= 0 ? fileName.substring(0, dot) : fileName;

        name = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");

        if (name.isEmpty()) {
            return "table";
        }
        if (Character.isDigit(name.charAt(0))) {
            name = "t_" + name;
        }
        if (name.length() > MAX_LENGTH) {
            name = name.substring(0, MAX_LENGTH).replaceAll("_+$", "");
        }
        return name;
    }
}
