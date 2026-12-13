package dev.fileloft.app.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.benmanes.caffeine.cache.Ticker;
import dev.fileloft.app.config.FileloftProperties;
import dev.fileloft.tables.session.SessionDatabase;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

class SessionRegistryTests {

    private static final Duration IDLE_TIMEOUT = Duration.ofMinutes(30);

    // A fake clock: tests move time forward by changing this value instead of waiting.
    private final AtomicLong nanos = new AtomicLong();
    private final Ticker ticker = nanos::get;

    private SessionRegistry registry;

    @BeforeEach
    void setUp() {
        FileloftProperties properties = new FileloftProperties(
                new FileloftProperties.Upload(DataSize.ofMegabytes(10)),
                new FileloftProperties.Session(IDLE_TIMEOUT),
                new FileloftProperties.Duckdb(DataSize.ofMegabytes(64)));
        registry = new SessionRegistry(properties, ticker);
    }

    @AfterEach
    void tearDown() {
        // Close every session, even if the test failed, so no databases or temp folders leak.
        registry.close();
    }

    @Test
    void createOpensANewSession() {
        String id = registry.create();

        assertThat(id).isNotBlank();
        assertThat(registry.find(id).isClosed()).isFalse();
        assertThat(registry.size()).isEqualTo(1);
    }

    @Test
    void createGivesEachSessionItsOwnDatabase() {
        String first = registry.create();
        String second = registry.create();

        assertThat(first).isNotEqualTo(second);
        assertThat(registry.find(first)).isNotSameAs(registry.find(second));
    }

    @Test
    void findThrowsForUnknownId() {
        assertThatThrownBy(() -> registry.find("unknown"))
                .isInstanceOf(SessionNotFoundException.class)
                .hasMessageContaining("unknown");
    }

    @Test
    void closeEndsTheSession() {
        String id = registry.create();
        SessionDatabase database = registry.find(id);

        registry.close(id);

        assertThat(database.isClosed()).isTrue();
        assertThat(registry.size()).isZero();
        assertThatThrownBy(() -> registry.find(id)).isInstanceOf(SessionNotFoundException.class);
    }

    @Test
    void closeThrowsForUnknownId() {
        assertThatThrownBy(() -> registry.close("unknown")).isInstanceOf(SessionNotFoundException.class);
    }

    @Test
    void idleSessionExpiresAndIsClosed() {
        String id = registry.create();
        SessionDatabase database = registry.find(id);

        advance(IDLE_TIMEOUT.plusMinutes(1));

        assertThat(registry.size()).isZero(); // size() runs Caffeine's clean-up, which processes expiry
        assertThat(database.isClosed()).isTrue();
        assertThatThrownBy(() -> registry.find(id)).isInstanceOf(SessionNotFoundException.class);
    }

    @Test
    void accessKeepsSessionAlive() {
        String id = registry.create();

        advance(Duration.ofMinutes(20));
        registry.find(id); // resets the idle timer
        advance(Duration.ofMinutes(20));

        // 40 minutes in total, but never 30 idle minutes in a row.
        assertThat(registry.find(id).isClosed()).isFalse();
    }

    @Test
    void shutdownClosesAllSessions() {
        SessionDatabase first = registry.find(registry.create());
        SessionDatabase second = registry.find(registry.create());

        registry.close();

        assertThat(first.isClosed()).isTrue();
        assertThat(second.isClosed()).isTrue();
        assertThat(registry.size()).isZero();
    }

    private void advance(Duration duration) {
        nanos.addAndGet(duration.toNanos());
    }
}
