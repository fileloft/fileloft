# 3. JdbcClient instead of JPA/Hibernate

Date: 2026-12-12 · Status: Accepted

## Context

Fileloft's tables have schemas that are only known at runtime (whatever columns the uploaded file has), nothing is persisted, and most work is set-based analytical SQL (filter, aggregate, join, dedupe) running in DuckDB.

## Decision

Access DuckDB with Spring's **`JdbcClient`** and plain SQL. Values are always bound as named parameters. Table and column names cannot be parameters, so they are mapped to internal names or quoted and escaped by one shared helper.

## Alternatives considered

- **JPA/Hibernate:** designed for fixed entity classes mapped to persistent tables. It cannot model runtime schemas, adds caching and change tracking that bring no value here, and has no maintained DuckDB dialect.
- **jOOQ:** excellent type-safe SQL, but its code generation assumes known schemas; its dynamic API adds a dependency for little gain at this stage.
- **Raw JDBC:** works, but `JdbcClient` gives the same control with far less boilerplate.

## Consequences

- Full control over the SQL DuckDB runs, including DuckDB-specific features.
- SQL injection through identifiers is a real risk, so the identifier helper is mandatory and covered by tests and review.
- No object mapping layer: query results are mapped explicitly.
