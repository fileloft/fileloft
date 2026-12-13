package dev.fileloft.app.tables;

import dev.fileloft.app.session.SessionRegistry;
import dev.fileloft.tables.rows.RowPage;
import dev.fileloft.tables.rows.RowReader;
import dev.fileloft.tables.session.SessionDatabase;
import java.sql.SQLException;
import org.springframework.stereotype.Service;

/** Reads tables that have been loaded into a session. */
@Service
public final class TableService {

    private final SessionRegistry registry;
    private final RowReader reader = new RowReader();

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
}
