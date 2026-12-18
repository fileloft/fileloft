package dev.fileloft.tables.catalog;

import dev.fileloft.tables.csv.Column;
import dev.fileloft.tables.csv.LoadedTable;
import dev.fileloft.tables.rows.TableNotFoundException;
import dev.fileloft.tables.sql.SqlIdentifiers;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Looks up and removes tables in a session's database.
 *
 * <p>Table names are matched exactly, the same way {@link dev.fileloft.tables.rows.RowReader} matches them.
 */
public final class TableCatalog {

    /**
     * Whether a table with exactly this name exists.
     *
     * @param connection the session's database connection
     * @param tableName the table's name in the database
     * @throws SQLException if the database fails
     */
    public boolean exists(Connection connection, String tableName) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        Objects.requireNonNull(tableName, "tableName");
        String sql = "SELECT count(*) FROM information_schema.tables WHERE table_name = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, tableName);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getLong(1) > 0;
            }
        }
    }

    /**
     * Describes a table: its row count and columns.
     *
     * @param connection the session's database connection
     * @param tableName the table's name in the database
     * @param displayName the name to show the user, usually the original file name
     * @return the table's name, display name, row count and columns in order
     * @throws TableNotFoundException if the table does not exist
     * @throws SQLException if the database fails
     */
    public LoadedTable describe(Connection connection, String tableName, String displayName) throws SQLException {
        Objects.requireNonNull(displayName, "displayName");
        if (!exists(connection, tableName)) {
            throw new TableNotFoundException(tableName);
        }
        long rowCount = countRows(connection, tableName);
        return new LoadedTable(tableName, displayName, rowCount, columns(connection, tableName));
    }

    /**
     * Deletes a table and all its rows.
     *
     * @param connection the session's database connection
     * @param tableName the table's name in the database
     * @throws TableNotFoundException if the table does not exist
     * @throws SQLException if the database fails
     */
    public void drop(Connection connection, String tableName) throws SQLException {
        if (!exists(connection, tableName)) {
            throw new TableNotFoundException(tableName);
        }
        // Identifiers can't be bound as parameters, so the name is quoted instead.
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE " + SqlIdentifiers.quote(tableName));
        }
    }

    private static long countRows(Connection connection, String tableName) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT count(*) FROM " + SqlIdentifiers.quote(tableName))) {
            rows.next();
            return rows.getLong(1);
        }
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
}
