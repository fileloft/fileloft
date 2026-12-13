package dev.fileloft.app.files;

/**
 * Thrown when an uploaded file is in a format Fileloft cannot open yet.
 *
 * <p>The message must never contain the file's name or content.
 */
public final class UnsupportedFormatException extends RuntimeException {

    public UnsupportedFormatException(String message) {
        super(message);
    }
}
