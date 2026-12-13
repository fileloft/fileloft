package dev.fileloft.tables.csv;

import dev.fileloft.tables.sql.SqlIdentifiers;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Loads CSV files into a session's database, one table per file.
 *
 * <p>Every column is loaded as text, so values such as leading zeros, long IDs and dates stay
 * exactly as they are in the file.
 */
public final class CsvLoader {

    /** A safety limit: a session never holds anywhere near this many tables with the same base name. */
    private static final int MAX_NAME_ATTEMPTS = 10_000;

    /**
     * Loads a UTF-8 CSV file into a new table with a unique, readable name.
     *
     * @param connection the session's database connection
     * @param csvFile a UTF-8 CSV file without a byte order mark
     * @param displayName the original file name, used to name the table and shown to the user
     * @return the loaded table's name, row count and columns
     * @throws SQLException if the file cannot be read as CSV
     */
    public LoadedTable load(Connection connection, Path csvFile, String displayName) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(csvFile, "csvFile");
        Objects.requireNonNull(displayName, "displayName");

        String tableName = freeTableName(connection, SqlIdentifiers.tableNameFor(displayName));
        String quoted = SqlIdentifiers.quote(tableName);

        // Identifiers can't be parameters, so the table name is quoted; the file path is a value, so it is bound.
        String create = "CREATE TABLE " + quoted + " AS SELECT * FROM read_csv(?, all_varchar = true)";
        try (PreparedStatement statement = connection.prepareStatement(create)) {
            statement.setString(1, csvFile.toString());
            statement.execute();
        }
        return new LoadedTable(tableName, displayName, countRows(connection, quoted), columns(connection, tableName));
    }

    private static List<Column> columns(Connection connection, String tableName) throws SQLException {
        String sql = "SELECT column_name, data_type FROM information_schema.columns "
                + "WHERE table_name = ? ORDER BY ordinal_position";
        List<Column> columns = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, tableName);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    columns.add(new Column(rows.getString("column_name"), rows.getString("data_type")));
                }
            }
        }
        return columns;
    }

    private static long countRows(Connection connection, String quotedTable) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT count(*) FROM " + quotedTable)) {
            rows.next();
            return rows.getLong(1);
        }
    }

    private static String freeTableName(Connection connection, String base) throws SQLException {
        if (!tableExists(connection, base)) {
            return base;
        }
        for (int n = 2; n <= MAX_NAME_ATTEMPTS; n++) {
            String suffix = "_" + n;
            String stem = base;
            if (stem.length() + suffix.length() > SqlIdentifiers.MAX_LENGTH) {
                stem = stem.substring(0, SqlIdentifiers.MAX_LENGTH - suffix.length())
                        .replaceAll("_+$", "");
            }
            String candidate = stem + suffix;
            if (!tableExists(connection, candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not find a free table name");
    }

    private static boolean tableExists(Connection connection, String tableName) throws SQLException {
        String sql = "SELECT count(*) FROM information_schema.tables WHERE lower(table_name) = lower(?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, tableName);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getLong(1) > 0;
            }
        }
    }
}
