package dev.fileloft.app.api.v1;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

/** Calls the session endpoints over real HTTP: controller, registry and error handling together. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SessionControllerTests {

    private static final String SESSIONS = "/api/v1/sessions";

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Test
    void createReturns201WithLocationAndId() throws Exception {
        HttpResponse<String> response = send("POST", SESSIONS);

        assertThat(response.statusCode()).isEqualTo(201);
        String location = response.headers().firstValue("Location").orElseThrow();
        assertThat(location).startsWith(SESSIONS + "/");
        String id = idFrom(location);
        assertThat(id).isNotBlank();
        assertThat(response.body()).contains("\"sessionId\":\"" + id + "\"");
    }

    @Test
    void deleteReturns204() throws Exception {
        String id = createSession();

        HttpResponse<String> response = send("DELETE", SESSIONS + "/" + id);

        assertThat(response.statusCode()).isEqualTo(204);
        assertThat(response.body()).isEmpty();
    }

    @Test
    void deleteUnknownSessionReturns404ProblemDetail() throws Exception {
        HttpResponse<String> response = send("DELETE", SESSIONS + "/unknown");

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).contains("application/problem+json");
        assertThat(response.body())
                .contains("\"type\":\"https://fileloft.dev/problems/session-not-found\"")
                .contains("\"status\":404")
                .contains("\"instance\":\"" + SESSIONS + "/unknown\"");
    }

    @Test
    void deleteTwiceReturns404() throws Exception {
        String id = createSession();

        assertThat(send("DELETE", SESSIONS + "/" + id).statusCode()).isEqualTo(204);
        assertThat(send("DELETE", SESSIONS + "/" + id).statusCode()).isEqualTo(404);
    }

    private String createSession() throws IOException, InterruptedException {
        HttpResponse<String> response = send("POST", SESSIONS);
        assertThat(response.statusCode()).isEqualTo(201);
        return idFrom(response.headers().firstValue("Location").orElseThrow());
    }

    private HttpResponse<String> send(String method, String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String idFrom(String location) {
        return location.substring(location.lastIndexOf('/') + 1);
    }
}
