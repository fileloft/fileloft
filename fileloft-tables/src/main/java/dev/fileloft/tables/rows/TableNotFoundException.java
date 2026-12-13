package dev.fileloft.tables.rows;

/**
 * Thrown when a table does not exist in a session's database.
 *
 * <p>The message never contains the table name, because it is derived from the user's file name.
 */
public final class TableNotFoundException extends RuntimeException {

    private final String tableName;

    public TableNotFoundException(String tableName) {
        super("Table not found");
        this.tableName = tableName;
    }

    /** Returns the name of the table that was not found. */
    public String tableName() {
        return tableName;
    }
}
