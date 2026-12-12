/**
 * Readers and writers for every file format Fileloft supports: CSV, TSV,
 * XLSX, JSON, JSONL, Parquet, TXT, Markdown and PDF (text and table
 * extraction, rendering to PDF), plus images to PDF.
 *
 * <p>Each format converts files to and from the shared model in
 * {@code dev.fileloft.core}, so the rest of Fileloft never deals with
 * file formats directly.
 */
package dev.fileloft.formats;
