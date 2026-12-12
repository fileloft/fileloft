# AGENTS.md

Instructions for AI coding assistants working in this repository. Human contributors: see [CONTRIBUTING.md](CONTRIBUTING.md).

## Project

Fileloft is an open-source file editor and exporter (tables, documents, PDFs). Java 25, Spring Boot 4.2, Maven multi-module, embedded DuckDB (in memory, one database per session) accessed with `JdbcClient` (no JPA). A React frontend will live in `fileloft-ui`.

## Build

- Always use the wrapper: `./mvnw verify` builds and tests everything. It must pass before a change is done.
- Format with `./mvnw spotless:apply`. Never bypass Spotless or skip tests (`-DskipTests`) in committed scripts or CI.

## Module structure

| Module | Owns |
|---|---|
| `fileloft-core` | Shared model, format interfaces, operations. Depends on no other Fileloft module. |
| `fileloft-formats` | All file format reading and writing, including PDF text/table extraction and rendering |
| `fileloft-tables` | Table editing on DuckDB |
| `fileloft-documents` | Text and Markdown document editing |
| `fileloft-pages` | PDF page assembly |
| `fileloft-detection` | Sensitive-data detection and masking |
| `fileloft-app` | Spring Boot web app: REST API (`/api/v1`), sessions, config |
| `fileloft-cli` | Command-line entry point |

- Library modules are plain Java: no Spring dependencies, no dependencies on `fileloft-app` or `fileloft-cli`. ArchUnit tests in `fileloft-app` enforce this; never weaken them.
- Base package `dev.fileloft`, organised by feature inside each module (e.g. `dev.fileloft.formats.csv`).
- The root POM holds versions (`dependencyManagement`, properties); modules declare dependencies without versions.

## Rules that must never break

1. Nothing persisted: no user data written to disk outside the session's temporary (tmpfs or encrypted) spill directory.
2. No file contents, cell values or document text in logs, metrics, error messages or exceptions.
3. No outbound network calls: no telemetry, no CDN assets, no DuckDB extension downloads.
4. SQL identifiers are never parameters: values use named parameters; table and column names go through one shared helper.
5. Hostile input is assumed: streaming uploads with size caps, zip-bomb limits, hardened XML, PDF limits and timeouts, time-limited regex, CSV/XLSX formula-injection escaping on export.

## Conventions

- Constructor injection only; records for DTOs and value types; errors as `ProblemDetail`.
- Every behaviour change ships with tests, including a failure case.
- Commit messages and PR titles follow Conventional Commits (`feat(formats): ...`, `fix(pdf): ...`, `build: ...`).
