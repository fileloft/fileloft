# 2. Embedded in-memory DuckDB for table data

Date: 2026-12-12 · Status: Accepted

## Context

Fileloft opens table files from a few rows to hundreds of megabytes, and needs paging, sorting, filtering, searching, merging, comparing and cleanup operations on them. Data must never be persisted, and each user's data must be isolated.

## Decision

Load table data into **embedded DuckDB**, running **in memory** inside the application process, with **one database per session**. Closing the session closes the database, which wipes its data. Each connection disables extension auto-install and auto-load, sets a memory limit, and uses a temporary directory on tmpfs or encrypted storage for spill.

## Alternatives considered

- **Plain Java collections:** simple for small files, but every operation (sort, filter, join, dedupe) would be hand-written and memory-bound.
- **H2 or SQLite:** embedded and familiar, but row-oriented and slower for analytical, column-heavy workloads.
- **A separate database server (e.g. PostgreSQL):** persistence and an extra service contradict the "nothing stored, nothing external" principle.

## Consequences

- Table operations become SQL, executed by a fast columnar engine with built-in CSV and Parquet readers.
- Large files are handled by spilling to the temporary directory instead of rewriting the engine.
- Memory per session must be budgeted and capped, especially on the hosted website.
- DuckDB is a native library; the build and Docker image must support the target platforms (amd64 and arm64).
