package dev.fileloft.app.api.v1;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

/** Uploads CSVs over real HTTP, then lists, pages through and closes the tables. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TableControllerTests {

    private static final String SESSIONS = "/api/v1/sessions";
    private static final String BOUNDARY = "----fileloft-test";
    private static final String PEOPLE =
            "name,age,city\nMeera Nair,34,\nArjun Rao,29,Pune\nSana Qureshi,41,Hyderabad\n";

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    private String sessionId;

    @BeforeEach
    void uploadPeople() throws Exception {
        sessionId = createSession();
        HttpResponse<String> upload = upload(sessionId, "people.csv", PEOPLE);
        assertThat(upload.statusCode()).isEqualTo(201);
    }

    @Test
    void returnsFirstPage() throws Exception {
        HttpResponse<String> response = get(rowsPath("people") + "?offset=0&limit=2");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body())
                .contains("\"columns\":[\"name\",\"age\",\"city\"]")
                .contains("\"rows\":[[\"Meera Nair\",\"34\",null],[\"Arjun Rao\",\"29\",\"Pune\"]]")
                .contains("\"offset\":0")
                .contains("\"limit\":2")
                .contains("\"totalRows\":3");
    }

    @Test
    void usesDefaultsWithoutParameters() throws Exception {
        HttpResponse<String> response = get(rowsPath("people"));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body())
                .contains("\"offset\":0")
                .contains("\"limit\":100")
                .contains("Sana Qureshi");
    }

    @Test
    void returnsLaterPage() throws Exception {
        HttpResponse<String> response = get(rowsPath("people") + "?offset=2&limit=2");

        assertThat(response.body()).contains("\"rows\":[[\"Sana Qureshi\",\"41\",\"Hyderabad\"]]");
    }

    @Test
    void returnsEmptyRowsPastTheEnd() throws Exception {
        HttpResponse<String> response = get(rowsPath("people") + "?offset=50");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"rows\":[]").contains("\"totalRows\":3");
    }

    @Test
    void unknownTableReturns404() throws Exception {
        HttpResponse<String> response = get(rowsPath("missing"));

        assertProblem(response, 404, "table-not-found", rowsPath("missing"));
    }

    @Test
    void unknownSessionReturns404() throws Exception {
        String path = SESSIONS + "/unknown/tables/people/rows";

        HttpResponse<String> response = get(path);

        assertProblem(response, 404, "session-not-found", path);
    }

    @Test
    void outOfRangeParametersReturn400() throws Exception {
        for (String query : new String[] {"?limit=0", "?limit=5000", "?offset=-1"}) {
            HttpResponse<String> response = get(rowsPath("people") + query);

            assertProblem(response, 400, "invalid-request", rowsPath("people"));
        }
    }

    @Test
    void listsTablesInLoadOrderWithTheirFileNames() throws Exception {
        assertThat(upload(sessionId, "Sales Q1.csv", "id,amount\n1,10\n").statusCode())
                .isEqualTo(201);

        HttpResponse<String> response = get(tablesPath());

        assertThat(response.statusCode()).isEqualTo(200);
        String body = response.body();
        assertThat(body)
                .contains("\"tableName\":\"people\"")
                .contains("\"displayName\":\"people.csv\"")
                .contains("\"rowCount\":3")
                .contains("\"tableName\":\"sales_q1\"")
                .contains("\"displayName\":\"Sales Q1.csv\"");
        assertThat(body.indexOf("\"people\"")).isLessThan(body.indexOf("\"sales_q1\""));
    }

    @Test
    void listIsEmptyForANewSession() throws Exception {
        String fresh = createSession();

        HttpResponse<String> response = get(SESSIONS + "/" + fresh + "/tables");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"tables\":[]}");
    }

    @Test
    void listForUnknownSessionReturns404() throws Exception {
        String path = SESSIONS + "/unknown/tables";

        assertProblem(get(path), 404, "session-not-found", path);
    }

    @Test
    void closingATableRemovesIt() throws Exception {
        HttpResponse<String> closed = delete(tablesPath() + "/people");

        assertThat(closed.statusCode()).isEqualTo(204);
        assertThat(closed.body()).isEmpty();
        assertThat(get(tablesPath()).body()).isEqualTo("{\"tables\":[]}");
        assertProblem(get(rowsPath("people")), 404, "table-not-found", rowsPath("people"));
    }

    @Test
    void closingOneTableKeepsTheOthers() throws Exception {
        assertThat(upload(sessionId, "sales.csv", "id,amount\n1,10\n").statusCode())
                .isEqualTo(201);

        delete(tablesPath() + "/people");

        assertThat(get(tablesPath()).body()).contains("\"sales\"").doesNotContain("\"people\"");
        assertThat(get(rowsPath("sales")).statusCode()).isEqualTo(200);
    }

    @Test
    void closingAnUnknownTableReturns404() throws Exception {
        String path = tablesPath() + "/missing";

        assertProblem(delete(path), 404, "table-not-found", path);
    }

    @Test
    void closingInAnUnknownSessionReturns404() throws Exception {
        String path = SESSIONS + "/unknown/tables/people";

        assertProblem(delete(path), 404, "session-not-found", path);
    }

    private String tablesPath() {
        return SESSIONS + "/" + sessionId + "/tables";
    }

    private HttpResponse<String> delete(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri(path)).DELETE().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String rowsPath(String table) {
        return SESSIONS + "/" + sessionId + "/tables/" + table + "/rows";
    }

    private void assertProblem(HttpResponse<String> response, int status, String type, String instance) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElseThrow()).contains("application/problem+json");
        assertThat(response.body())
                .contains("\"type\":\"https://fileloft.dev/problems/" + type + "\"")
                .contains("\"instance\":\"" + instance + "\"");
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri(path)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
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

    private HttpResponse<String> upload(String id, String fileName, String content)
            throws IOException, InterruptedException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(bytes("--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n"
                + "Content-Type: text/csv\r\n\r\n"));
        body.write(bytes(content));
        body.write(bytes("\r\n--" + BOUNDARY + "--\r\n"));
        HttpRequest request = HttpRequest.newBuilder(uri(SESSIONS + "/" + id + "/files"))
                .header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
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
