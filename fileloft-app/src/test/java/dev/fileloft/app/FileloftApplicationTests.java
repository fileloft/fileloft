package dev.fileloft.app;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Checks that the whole Spring application starts. If any bean or setting is
 * misconfigured, startup fails and so does this test.
 */
@SpringBootTest
class FileloftApplicationTests {

    @Test
    void contextLoads() {
        // Nothing to assert: reaching this method means the application started.
    }
}
