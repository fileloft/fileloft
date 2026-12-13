package dev.fileloft.app.error;

import dev.fileloft.app.session.SessionNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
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

    @ExceptionHandler(SessionNotFoundException.class)
    ProblemDetail sessionNotFound(SessionNotFoundException ex, HttpServletRequest request) {
        return problem(
                request,
                HttpStatus.NOT_FOUND,
                "session-not-found",
                "Session not found",
                "The session does not exist or has expired.");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled error", ex);
        return problem(
                request, HttpStatus.INTERNAL_SERVER_ERROR, "internal-error", "Internal error", "Something went wrong.");
    }

    private static ProblemDetail problem(
            HttpServletRequest request, HttpStatus status, String type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(PROBLEM_BASE + type));
        problem.setTitle(title);
        // The path of the request that failed, e.g. /api/v1/sessions/abc.
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }
}
