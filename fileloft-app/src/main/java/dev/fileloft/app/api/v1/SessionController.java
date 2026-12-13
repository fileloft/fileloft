package dev.fileloft.app.api.v1;

import dev.fileloft.app.session.SessionRegistry;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST endpoints for creating and ending sessions. */
@Tag(name = "Sessions", description = "Create and close private sessions.")
@RestController
@RequestMapping("/api/v1/sessions")
public final class SessionController {

    private final SessionRegistry registry;

    SessionController(SessionRegistry registry) {
        this.registry = registry;
    }

    /** Creates a session; responds 201 with its ID in the body and its URL in the {@code Location} header. */
    @PostMapping
    public ResponseEntity<SessionResponse> create() {
        String id = registry.create();
        URI location = URI.create("/api/v1/sessions/" + id);
        return ResponseEntity.created(location).body(new SessionResponse(id));
    }

    /** Ends a session and wipes its data; responds 204, or 404 if the session does not exist. */
    @DeleteMapping("/{sessionId}")
    public ResponseEntity<Void> delete(@PathVariable String sessionId) {
        registry.close(sessionId);
        return ResponseEntity.noContent().build();
    }
}
