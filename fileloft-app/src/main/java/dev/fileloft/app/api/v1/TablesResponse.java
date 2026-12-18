package dev.fileloft.app.api.v1;

import dev.fileloft.tables.csv.LoadedTable;
import java.util.List;

/**
 * The tables in a session, in the order they were loaded.
 *
 * <p>The list is wrapped in an object so fields such as paging can be added later without breaking clients.
 *
 * @param tables the tables; empty when none are loaded
 */
public record TablesResponse(List<TableResponse> tables) {

    public TablesResponse {
        tables = List.copyOf(tables);
    }

    /** Converts loaded tables to their API form. */
    static TablesResponse from(List<LoadedTable> tables) {
        return new TablesResponse(tables.stream().map(TableResponse::from).toList());
    }
}
