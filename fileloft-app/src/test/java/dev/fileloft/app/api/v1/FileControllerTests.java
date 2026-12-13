package dev.fileloft.app.api.v1;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Uploads files over real HTTP: multipart handling, the import pipeline and error responses together.
 *
 * <p>The upload limit is lowered to 1 KB here so the size check can be tested with a small file.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "fileloft.upload.max-size=1KB")
class FileControllerTests {

    private static final String SESSIONS = "/api/v1/sessions";
    private static final String BOUNDARY = "----fileloft-test";
    private static final String PEOPLE = "name,age\nMeera,34\n";

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Test
    void uploadReturns201WithTable() throws Exception {
        String id = createSession();

        HttpResponse<String> response = upload(id, "people.csv", bytes(PEOPLE));

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.headers().firstValue("Location").orElseThrow())
                .isEqualTo(SESSIONS + "/" + id + "/tables/people");
        assertThat(response.body())
                .contains("\"tableName\":\"people\"")
                .contains("\"displayName\":\"people.csv\"")
                .contains("\"rowCount\":1")
                .contains("{\"name\":\"name\",\"type\":\"VARCHAR\"}")
                .contains("{\"name\":\"age\",\"type\":\"VARCHAR\"}");
    }

    @Test
    void unknownSessionReturns404() throws Exception {
        HttpResponse<String> response = upload("unknown", "people.csv", bytes(PEOPLE));

        assertProblem(response, 404, "session-not-found", SESSIONS + "/unknown/files");
    }

    @Test
    void emptyFileReturns400() throws Exception {
        String id = createSession();

        HttpResponse<String> response = upload(id, "empty.csv", new byte[0]);

        assertProblem(response, 400, "empty-file", SESSIONS + "/" + id + "/files");
    }

    @Test
    void binaryFileReturns400() throws Exception {
        String id = createSession();

        HttpResponse<String> response = upload(id, "fake.csv", new byte[] {'P', 'K', 3, 4, 0, 0, 'x'});

        assertProblem(response, 400, "not-text", SESSIONS + "/" + id + "/files");
    }

    @Test
    void nonCsvReturns415() throws Exception {
        String id = createSession();

        HttpResponse<String> response = upload(id, "photo.png", bytes(PEOPLE));

        assertProblem(response, 415, "unsupported-format", SESSIONS + "/" + id + "/files");
    }

    @Test
    void tooLargeReturns413() throws Exception {
        String id = createSession();

        HttpResponse<String> response = upload(id, "big.csv", bytes("name,age\n" + "Meera,34\n".repeat(250)));

        assertProblem(response, 413, "file-too-large", SESSIONS + "/" + id + "/files");
        assertThat(response.body()).contains("limit");
    }

    @Test
    void missingFilePartReturns400() throws Exception {
        String id = createSession();
        String body = "--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; name=\"other\"\r\n\r\n"
                + "hello\r\n"
                + "--" + BOUNDARY + "--\r\n";

        HttpResponse<String> response = sendMultipart(id, bytes(body));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).contains("application/problem+json");
    }

    private void assertProblem(HttpResponse<String> response, int status, String type, String instance) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).contains("application/problem+json");
        assertThat(response.body())
                .contains("\"type\":\"https://fileloft.dev/problems/" + type + "\"")
                .contains("\"status\":" + status)
                .contains("\"instance\":\"" + instance + "\"");
    }

    private String createSession() throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri(SESSIONS))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(201);
        String location = response.headers().firstValue("Location").orElseThrow();
        return location.substring(location.lastIndexOf('/') + 1);
    }

    /** Sends one file as the multipart part named {@code file}, the way a browser form would. */
    private HttpResponse<String> upload(String sessionId, String fileName, byte[] content)
            throws IOException, InterruptedException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(bytes("--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n"));
        body.write(content);
        body.write(bytes("\r\n--" + BOUNDARY + "--\r\n"));
        return sendMultipart(sessionId, body.toByteArray());
    }

    private HttpResponse<String> sendMultipart(String sessionId, byte[] body) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri(SESSIONS + "/" + sessionId + "/files"))
                .header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
