package dev.fileloft.app.files;

/** Thrown when an uploaded file has no content. */
public final class EmptyFileException extends RuntimeException {

    public EmptyFileException() {
        super("The file is empty");
    }
}
