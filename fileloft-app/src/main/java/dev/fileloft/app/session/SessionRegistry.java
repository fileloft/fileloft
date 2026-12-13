package dev.fileloft.app.session;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.RemovalCause;
import com.github.benmanes.caffeine.cache.Scheduler;
import com.github.benmanes.caffeine.cache.Ticker;
import dev.fileloft.app.config.FileloftProperties;
import dev.fileloft.tables.session.SessionDatabase;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Keeps track of every live session: session ID to its private {@link SessionDatabase}.
 *
 * <p>A session expires after it has not been used for the configured idle timeout. However a session ends (expiry,
 * an explicit close, or application shutdown), its database is closed, which wipes its data.
 */
@Component
public final class SessionRegistry implements AutoCloseable {

    private final Cache<String, SessionDatabase> sessions;
    private final long memoryLimitBytes;

    /** Used by Spring: real clock. */
    @Autowired
    public SessionRegistry(FileloftProperties properties) {
        this(properties, Ticker.systemTicker());
    }

    /** Used by tests: a fake clock (ticker) lets them jump forward in time instead of waiting. */
    SessionRegistry(FileloftProperties properties, Ticker ticker) {
        this.memoryLimitBytes = properties.duckdb().memoryLimit().toBytes();
        Duration idleTimeout = properties.session().idleTimeout();

        this.sessions = Caffeine.newBuilder()
                // Sliding timeout: every access resets the session's timer.
                .expireAfterAccess(idleTimeout)
                // The one place a session's database is closed, whatever the reason it ended.
                .removalListener((String id, SessionDatabase database, RemovalCause cause) -> {
                    if (database != null) {
                        database.close();
                    }
                })
                // Run the listener immediately on the calling thread, so shutdown waits for every close.
                .executor(Runnable::run)
                // Expire idle sessions promptly even when no requests arrive.
                .scheduler(Scheduler.systemScheduler())
                .ticker(ticker)
                .build();
    }

    /** Creates a new session with an empty database and returns its ID. */
    public String create() {
        String id = UUID.randomUUID().toString();
        try {
            sessions.put(id, SessionDatabase.open(memoryLimitBytes));
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Could not open a session database", e);
        }
        return id;
    }

    /**
     * Returns the session's database and resets its idle timer.
     *
     * @throws SessionNotFoundException if the session does not exist or has expired
     */
    public SessionDatabase find(String id) {
        SessionDatabase database = sessions.getIfPresent(id);
        if (database == null) {
            throw new SessionNotFoundException(id);
        }
        return database;
    }

    /**
     * Ends a session now and wipes its data.
     *
     * @throws SessionNotFoundException if the session does not exist or has expired
     */
    public void close(String id) {
        SessionDatabase removed = sessions.asMap().remove(id);
        if (removed == null) {
            throw new SessionNotFoundException(id);
        }
    }

    /** Number of live sessions. */
    public long size() {
        sessions.cleanUp();
        return sessions.estimatedSize();
    }

    /** Called by Spring on shutdown: closes every remaining session. */
    @Override
    public void close() {
        sessions.invalidateAll();
        sessions.cleanUp();
    }
}
