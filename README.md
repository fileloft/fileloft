# Fileloft

Open-source file editor and exporter: edit, convert, merge and clean tables, documents and PDFs.

> **Status: early development.** Fileloft is not usable yet. The project skeleton is in place and the first features (opening, viewing and exporting table files) are being built.

## What it will do

- **Open and edit tables:** CSV, TSV, XLSX, JSON, JSONL and Parquet, in a fast grid with sort, filter and search.
- **Convert between formats:** export any table to any supported table format.
- **Clean data:** remove duplicates, trim spaces, split and merge columns, find and replace, compare two files.
- **PDF tools:** merge, split, rotate, reorder and delete pages, extract text and tables, turn images into a PDF.
- **Work with many files at once:** merge tables or documents, batch-convert, apply the same edits to many files.
- **Find and mask sensitive data:** emails, phone numbers, card numbers and custom patterns.
- **Self-host or use the website:** run it yourself with Docker, or use the official hosted site.

## Privacy

- **Self-hosted, files never leave your machine.**
- On the official website, files go only to that server, are processed in memory and are deleted after use.
- Nothing is stored, no telemetry, no third-party services, no CDN assets.

## Build from source

Requirements: **JDK 25**. Maven is not needed; the repository includes the Maven Wrapper.

```bash
./mvnw verify                                   # build and run all tests
java -jar fileloft-app/target/fileloft-app-0.1.0-SNAPSHOT.jar
```

Then open <http://localhost:8080/actuator/health>.

## Project structure

| Module | Purpose |
|---|---|
| `fileloft-core` | Shared model, format interfaces and operations (no other Fileloft dependencies) |
| `fileloft-formats` | Reading and writing every supported file format, including PDF |
| `fileloft-tables` | Table editing on an in-memory DuckDB database per session |
| `fileloft-documents` | Editing text and Markdown documents |
| `fileloft-pages` | Page tools for PDFs: merge, split, rotate, reorder |
| `fileloft-detection` | Detecting and masking sensitive data |
| `fileloft-app` | The Spring Boot web application (REST API, sessions, UI) |
| `fileloft-cli` | Command-line tool using the same modules, no server |

Design decisions are recorded in [`docs/adr`](docs/adr).

## Contributing

Contributions are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md). Please report security issues privately as described in [SECURITY.md](SECURITY.md).

## License

[Apache License 2.0](LICENSE)
