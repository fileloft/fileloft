package dev.fileloft.app.error;

import dev.fileloft.app.config.FileloftProperties;
import dev.fileloft.app.files.EmptyFileException;
import dev.fileloft.app.files.UnreadableFileException;
import dev.fileloft.app.files.UnsupportedFormatException;
import dev.fileloft.app.session.SessionNotFoundException;
import dev.fileloft.formats.text.NotTextException;
import dev.fileloft.tables.rows.TableNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.nio.charset.CharacterCodingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns exceptions from any controller into RFC 9457 {@link ProblemDetail} responses.
 *
 * <p>Spring's own errors (unknown method, malformed request, ...) are handled by the parent class. Error responses
 * never include exception messages, which could contain internal details or file data; unexpected errors are logged
 * on the server instead.
 */
@RestControllerAdvice
public final class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static final String PROBLEM_BASE = "https://fileloft.dev/problems/";

    private final FileloftProperties properties;

    ApiExceptionHandler(FileloftProperties properties) {
        this.properties = properties;
    }

    @ExceptionHandler(SessionNotFoundException.class)
    ProblemDetail sessionNotFound(SessionNotFoundException ex, HttpServletRequest request) {
        return problem(
                request.getRequestURI(),
                HttpStatus.NOT_FOUND,
                "session-not-found",
                "Session not found",
                "The session does not exist or has expired.");
    }

    @ExceptionHandler(TableNotFoundException.class)
    ProblemDetail tableNotFound(TableNotFoundException ex, HttpServletRequest request) {
        return problem(
                request.getRequestURI(),
                HttpStatus.NOT_FOUND,
                "table-not-found",
                "Table not found",
                "The table does not exist in this session.");
    }

    @ExceptionHandler(EmptyFileException.class)
    ProblemDetail emptyFile(EmptyFileException ex, HttpServletRequest request) {
        return problem(
                request.getRequestURI(), HttpStatus.BAD_REQUEST, "empty-file", "Empty file", "The file is empty.");
    }

    @ExceptionHandler(NotTextException.class)
    ProblemDetail notText(NotTextException ex, HttpServletRequest request) {
        return problem(
                request.getRequestURI(),
                HttpStatus.BAD_REQUEST,
                "not-text",
                "Not a text file",
                "The file does not appear to be text.");
    }

    @ExceptionHandler(UnsupportedFormatException.class)
    ProblemDetail unsupportedFormat(UnsupportedFormatException ex, HttpServletRequest request) {
        return problem(
                request.getRequestURI(),
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "unsupported-format",
                "Unsupported format",
                "Only CSV files are supported for now.");
    }

    @ExceptionHandler(UnreadableFileException.class)
    ProblemDetail unreadableFile(UnreadableFileException ex, HttpServletRequest request) {
        // Only the cause's type: database parse errors can quote the offending line, i.e. file data.
        Throwable cause = ex.getCause();
        log.info(
                "Unreadable upload: {}",
                cause == null ? "unknown" : cause.getClass().getSimpleName());
        String detail = cause instanceof CharacterCodingException
                ? "The file has characters that are not valid in its encoding."
                : "The file could not be read as CSV.";
        return problem(
                request.getRequestURI(), HttpStatus.UNPROCESSABLE_ENTITY, "unreadable-file", "Unreadable file", detail);
    }

    /** Spring throws this before the controller runs, when an upload is over the multipart limit. */
    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        long limitMb = properties.upload().maxSize().toMegabytes();
        ProblemDetail body = problem(
                path(request),
                HttpStatus.CONTENT_TOO_LARGE,
                "file-too-large",
                "File too large",
                "The file is larger than the " + limitMb + " MB limit.");
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE)
                .headers(headers)
                .body(body);
    }

    /** Spring throws this when request parameters break their constraints, for example {@code limit=0}. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = problem(
                path(request),
                HttpStatus.BAD_REQUEST,
                "invalid-request",
                "Invalid request",
                "One or more request parameters are out of range.");
        return ResponseEntity.badRequest().headers(headers).body(body);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled error", ex);
        return problem(
                request.getRequestURI(),
                HttpStatus.INTERNAL_SERVER_ERROR,
                "internal-error",
                "Internal error",
                "Something went wrong.");
    }

    private static String path(WebRequest request) {
        return request instanceof ServletWebRequest servlet
                ? servlet.getRequest().getRequestURI()
                : "/";
    }

    private static ProblemDetail problem(String path, HttpStatus status, String type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(PROBLEM_BASE + type));
        problem.setTitle(title);
        // The path of the request that failed, e.g. /api/v1/sessions/abc.
        problem.setInstance(URI.create(path));
        return problem;
    }
}
