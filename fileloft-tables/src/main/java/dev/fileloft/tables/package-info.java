/**
 * Table editing for Fileloft: loading tables into the session's in-memory
 * DuckDB database, paging, sorting, filtering and searching, applying edit
 * operations, merging and comparing tables, and cleanup queries.
 *
 * <p>Column and table names are never passed as SQL parameters; they are
 * mapped to internal names or quoted by one shared helper. Values always use
 * named parameters.
 */
package dev.fileloft.tables;
