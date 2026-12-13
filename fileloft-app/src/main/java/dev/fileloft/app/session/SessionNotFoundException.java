package dev.fileloft.app.session;

/** Thrown when a session ID does not exist or has expired; returned to clients as 404. */
public final class SessionNotFoundException extends RuntimeException {

    private final String sessionId;

    public SessionNotFoundException(String sessionId) {
        super("Session not found: " + sessionId);
        this.sessionId = sessionId;
    }

    public String sessionId() {
        return sessionId;
    }
}
