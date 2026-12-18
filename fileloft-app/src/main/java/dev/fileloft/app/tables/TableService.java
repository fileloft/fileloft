package dev.fileloft.app.tables;

import dev.fileloft.app.session.SessionRegistry;
import dev.fileloft.tables.catalog.TableCatalog;
import dev.fileloft.tables.csv.LoadedTable;
import dev.fileloft.tables.rows.RowPage;
import dev.fileloft.tables.rows.RowReader;
import dev.fileloft.tables.session.SessionDatabase;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Lists, reads and closes the tables loaded into a session. */
@Service
public final class TableService {

    private final SessionRegistry registry;
    private final RowReader reader = new RowReader();
    private final TableCatalog catalog = new TableCatalog();

    public TableService(SessionRegistry registry) {
        this.registry = registry;
    }

    /**
     * Reads one page of a table's rows.
     *
     * @param sessionId the session that holds the table
     * @param tableName the table's name in the database
     * @param offset the index of the first row, counting from 0
     * @param limit the most rows to read, from 1 to {@link RowReader#MAX_LIMIT}
     * @return the page of rows
     * @throws dev.fileloft.app.session.SessionNotFoundException if the session does not exist
     * @throws dev.fileloft.tables.rows.TableNotFoundException if the table does not exist
     */
    public RowPage rows(String sessionId, String tableName, long offset, int limit) {
        SessionDatabase db = registry.find(sessionId);
        try {
            // Same lock as uploads: one connection, used by one request at a time.
            synchronized (db) {
                return reader.read(db.connection(), tableName, offset, limit);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not read rows", e);
        }
    }

    /**
     * Lists the session's tables in the order they were loaded.
     *
     * @param sessionId the session to list
     * @return each table's name, display name, row count and columns
     * @throws dev.fileloft.app.session.SessionNotFoundException if the session does not exist
     */
    public List<LoadedTable> list(String sessionId) {
        SessionDatabase db = registry.find(sessionId);
        try {
            synchronized (db) {
                List<LoadedTable> tables = new ArrayList<>();
                for (Map.Entry<String, String> table : db.tables().entrySet()) {
                    // Skip a recorded table that is no longer in the database, rather than failing the whole list.
                    if (catalog.exists(db.connection(), table.getKey())) {
                        tables.add(catalog.describe(db.connection(), table.getKey(), table.getValue()));
                    }
                }
                return tables;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not list tables", e);
        }
    }

    /**
     * Closes one table: deletes it and all its rows from the session. The rest of the session is untouched.
     *
     * @param sessionId the session that holds the table
     * @param tableName the table's name in the database
     * @throws dev.fileloft.app.session.SessionNotFoundException if the session does not exist
     * @throws dev.fileloft.tables.rows.TableNotFoundException if the table does not exist
     */
    public void close(String sessionId, String tableName) {
        SessionDatabase db = registry.find(sessionId);
        try {
            synchronized (db) {
                catalog.drop(db.connection(), tableName);
                db.removeTable(tableName);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not close the table", e);
        }
    }
}
