package dev.fileloft.app.files;

/**
 * Thrown when an uploaded file cannot be read in its format, for example a CSV that cannot be
 * parsed or that has bytes which are not valid in its encoding.
 *
 * <p>The message must never contain the file's name or content; the original error is kept as
 * the cause for the server logs.
 */
public final class UnreadableFileException extends RuntimeException {

    public UnreadableFileException(String message, Throwable cause) {
        super(message, cause);
    }
}
