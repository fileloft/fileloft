package dev.fileloft.tables.rows;

import dev.fileloft.tables.sql.SqlIdentifiers;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Reads a table's rows one page at a time, in the order they appeared in the file.
 *
 * <p>Works on any loaded table, whatever format it came from.
 */
public final class RowReader {

    /** The most rows one page can hold. */
    public static final int MAX_LIMIT = 1000;

    /**
     * Reads up to {@code limit} rows starting at row {@code offset}.
     *
     * @param connection the session's database connection
     * @param tableName the table's name in the database
     * @param offset the index of the first row to read, counting from 0
     * @param limit the most rows to read, from 1 to {@link #MAX_LIMIT}
     * @return the page; its rows are empty when {@code offset} is past the end of the table
     * @throws IllegalArgumentException if {@code offset} or {@code limit} is out of range
     * @throws TableNotFoundException if the table does not exist
     * @throws SQLException if the database fails
     */
    public RowPage read(Connection connection, String tableName, long offset, int limit) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(tableName, "tableName");
        if (offset < 0) {
            throw new IllegalArgumentException("offset must not be negative");
        }
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_LIMIT);
        }
        if (!tableExists(connection, tableName)) {
            throw new TableNotFoundException(tableName);
        }

        String table = SqlIdentifiers.quote(tableName);
        long totalRows = countRows(connection, table);

        // rowid keeps the file's order; without ORDER BY, SQL promises no order at all.
        String sql = "SELECT * FROM " + table + " ORDER BY rowid LIMIT ? OFFSET ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            statement.setLong(2, offset);
            try (ResultSet result = statement.executeQuery()) {
                ResultSetMetaData meta = result.getMetaData();
                int columnCount = meta.getColumnCount();

                List<String> columns = new ArrayList<>(columnCount);
                for (int i = 1; i <= columnCount; i++) {
                    columns.add(meta.getColumnName(i));
                }

                List<List<String>> rows = new ArrayList<>();
                while (result.next()) {
                    List<String> row = new ArrayList<>(columnCount);
                    for (int i = 1; i <= columnCount; i++) {
                        row.add(result.getString(i));
                    }
                    rows.add(row);
                }
                return new RowPage(columns, rows, offset, limit, totalRows);
            }
        }
    }

    private static long countRows(Connection connection, String quotedTable) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT count(*) FROM " + quotedTable)) {
            rows.next();
            return rows.getLong(1);
        }
    }

    private static boolean tableExists(Connection connection, String tableName) throws SQLException {
        String sql = "SELECT count(*) FROM information_schema.tables WHERE table_name = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, tableName);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getLong(1) > 0;
            }
        }
    }
}
