package dev.fileloft.formats.text;

/**
 * Thrown when a file's bytes look binary rather than text, so it cannot be
 * read as a text format such as CSV.
 *
 * <p>The message must never contain any of the file's content.
 */
public final class NotTextException extends RuntimeException {

    public NotTextException(String message) {
        super(message);
    }
}
