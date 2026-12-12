# 4. Modules organised by capability, not by file format

Date: 2026-12-12 · Status: Accepted

## Context

An early plan had a module per concern mixed with a module per format (`formats`, `pdf`, `engine`, `detection`). PDF concerns could land in either `formats` or `pdf`, and document editing had no clear home. Fileloft is about what users do with files, not about any single format.

## Decision

Organise library modules by **capability**:

- `fileloft-formats`: every conversion between files and the shared model, for all formats including PDF (text and table extraction, rendering to PDF) and images to PDF
- `fileloft-tables`: table editing
- `fileloft-documents`: document editing
- `fileloft-pages`: page assembly (PDF today, the only paged format)
- `fileloft-detection`: sensitive-data detection and masking

`fileloft-core` defines the shared model and the interfaces each format implements.

## Alternatives considered

- **A module per format** (`csv`, `xlsx`, `pdf`...): isolates heavy libraries, but many small modules and duplicated plumbing.
- **Keeping a separate `pdf` module:** splits PDF reading from other format conversions and leaves documents without a home.

## Consequences

- Every module has one clear job; adding a format means adding an adapter in `fileloft-formats` only.
- `fileloft-formats` carries heavy libraries (Apache POI, PDFBox). If that becomes a problem, heavy formats can move into their own modules without changing other modules.
