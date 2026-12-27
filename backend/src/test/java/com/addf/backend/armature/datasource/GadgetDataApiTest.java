package com.addf.backend.armature.datasource;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code /gadgetInstance/{id}/data} (SPEC-INC-04, 04a): one link serves every kind of data source, read
 * on the server as the signed in person, shaped by {@code select} and {@code map}.
 */
@TestPropertySource(properties = "armature.datasource.allowed-hosts=127.0.0.1")
class GadgetDataApiTest extends ApiTest {

    /** What the stand in REST service answers: TMF style usage records. */
    private static final String USAGE = """
            [{"id":"u1","@type":"Usage","usageDate":"2026-12-07","usageCharacteristic":[{"name":"dataGB","value":4.1}]},
             {"id":"u2","@type":"Usage","usageDate":"2026-12-08","usageCharacteristic":[{"name":"dataGB","value":19.6}]}]
            """;

    private HttpServer service;
    private final AtomicReference<String> lastApiKey = new AtomicReference<>();
    private String boardId;
    private String rowId;

    @BeforeEach
    void serviceAndBoard() throws IOException {
        service = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        service.createContext("/usage", exchange -> {
            lastApiKey.set(exchange.getRequestHeaders().getFirst("X-Api-Key"));
            byte[] body = USAGE.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        service.createContext("/broken", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        service.start();
        JsonNode board = body(client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\": \"Data\", \"rows\": [{\"structure\": \"one_col\"}]}").exchange());
        boardId = board.get("id").asString();
        rowId = board.get("rows").get(0).get("id").asString();
    }

    @AfterEach
    void stopService() {
        service.stop(0);
    }

    @Test
    void aStaticSourceAnswersItsValue() {
        JsonNode gadget = place("{\"@type\":\"StaticJsonSource\",\"value\":[{\"name\":\"Fiber\",\"value\":3}]}");
        String data = gadget.get("_links").get("arm:data").get("href").asString();
        assertThat(data).isEqualTo(gadget.get("href").asString() + "/data");

        var response = client.get().uri(data).exchange();
        response.expectStatus().isOk();
        String etag = response.returnResult().getResponseHeaders().getETag();
        JsonNode read = body(client.get().uri(data).exchange());
        assertThat(read.get("@type").asString()).isEqualTo("GadgetData");
        assertThat(read.get("dataSource").get("updateMode").asString()).isEqualTo("none");
        assertThat(read.get("value").get(0).get("value").asInt()).isEqualTo(3);

        client.get().uri(data).header("If-None-Match", etag).exchange().expectStatus().isNotModified();
    }

    @Test
    void aRestSourceIsReadOnTheServerAndShaped() {
        String endpoint = endpoint("http://127.0.0.1:" + service.getAddress().getPort(), "header", "X-Api-Key", "s3cret");
        JsonNode gadget = place("{\"@type\":\"RestSource\",\"endpoint\":{\"id\":\"" + endpoint + "\"},\"path\":\"/usage\","
                + "\"updateMode\":\"poll\",\"map\":{\"name\":\"/usageDate\",\"value\":\"/usageCharacteristic/0/value\"}}");

        JsonNode read = body(client.get().uri(gadget.get("_links").get("arm:data").get("href").asString()).exchange());
        assertThat(read.get("value").toString()).isEqualTo(
                "[{\"name\":\"2026-12-07\",\"value\":4.1},{\"name\":\"2026-12-08\",\"value\":19.6}]");
        assertThat(read.get("dataSource").get("updateMode").asString()).isEqualTo("poll");
        assertThat(read.get("dataSource").get("endpoint").get("id").asString()).isEqualTo(endpoint);
        assertThat(lastApiKey.get()).isEqualTo("s3cret");
    }

    @Test
    void aGadgetWithoutADataSourceHasNoDataLink() {
        JsonNode gadget = body(client.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .body("{\"@type\":\"TextGadget\",\"board\":{\"id\":\"" + boardId + "\"},\"row\":{\"id\":\"" + rowId + "\"}}")
                .exchange());
        assertThat(gadget.get("_links").has("arm:data")).isFalse();
        expectProblem(client.get().uri(gadget.get("href").asString() + "/data").exchange(), ProblemType.RESOURCE_NOT_FOUND);
    }

    @Test
    void someoneWhoCannotReadTheBoardCannotReadItsData() {
        JsonNode gadget = place("{\"@type\":\"StaticJsonSource\",\"value\":1}");
        expectProblem(signedIn.as(SignedInClients.CAROL).get().uri(gadget.get("href").asString() + "/data").exchange(),
                ProblemType.RESOURCE_NOT_FOUND);
    }

    @Test
    @ProducesProblem("data-source-invalid")
    void anAddressOutsideTheAllowListIsRefused() {
        String endpoint = endpoint("http://169.254.169.254/latest", "none", null, null);
        JsonNode gadget = place("{\"@type\":\"RestSource\",\"endpoint\":{\"id\":\"" + endpoint + "\"}}");
        expectProblem(client.get().uri(gadget.get("href").asString() + "/data").exchange(), ProblemType.DATA_SOURCE_INVALID)
                .jsonPath("$.errors[0].pointer").isEqualTo("/properties/dataSource/endpoint/id")
                .jsonPath("$._links.gadgetInstance.href").isEqualTo(gadget.get("href").asString());

        JsonNode unknown = place("{\"@type\":\"CarrierPigeonSource\"}");
        expectProblem(client.get().uri(unknown.get("href").asString() + "/data").exchange(), ProblemType.DATA_SOURCE_INVALID)
                .jsonPath("$.errors[0].pointer").isEqualTo("/properties/dataSource/@type");
    }

    @Test
    @ProducesProblem("data-source-unavailable")
    void aSourceThatFailsIsReportedWithARetryLink() {
        String endpoint = endpoint("http://127.0.0.1:" + service.getAddress().getPort(), "none", null, null);
        JsonNode gadget = place("{\"@type\":\"RestSource\",\"endpoint\":{\"id\":\"" + endpoint + "\"},\"path\":\"/broken\"}");
        expectProblem(client.get().uri(gadget.get("href").asString() + "/data").exchange(),
                ProblemType.DATA_SOURCE_UNAVAILABLE)
                .jsonPath("$._links.retry.href").isEqualTo(gadget.get("href").asString() + "/data");
    }

    private JsonNode place(String dataSource) {
        return body(client.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .body("{\"@type\":\"BarChartGadget\",\"title\":\"Usage\",\"board\":{\"id\":\"" + boardId
                        + "\"},\"row\":{\"id\":\"" + rowId + "\"},\"properties\":{\"dataSource\":" + dataSource + "}}")
                .exchange());
    }

    private String endpoint(String address, String authType, String header, String secret) {
        String body = "{\"name\":\"Usage service\",\"address\":\"" + address + "\",\"authType\":\"" + authType + "\""
                + (header == null ? "" : ",\"authHeaderName\":\"" + header + "\"")
                + (secret == null ? "" : ",\"credentialValue\":\"" + secret + "\"") + "}";
        // Endpoints are the platform's: Erin, a Capability Admin, adds them (SPEC-INC-10, 10c).
        return body(signedIn.as(SignedInClients.ERIN).post().uri("/api/endpoints").contentType(MediaType.APPLICATION_JSON).body(body).exchange())
                .get("id").asString();
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();

    static JsonNode body(RestTestClient.ResponseSpec response) {
        return JSON.readTree(response.expectBody(String.class).returnResult().getResponseBody());
    }
}
