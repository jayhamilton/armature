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
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;

/** {@code /api/endpoints} (SPEC-INC-14, 14a): who may list, change, and test the endpoints gadgets read. */
@TestPropertySource(properties = "armature.datasource.allowed-hosts=127.0.0.1")
class EndpointApiTest extends ApiTest {

    private HttpServer service;
    private final AtomicReference<String> lastApiKey = new AtomicReference<>();

    @BeforeEach
    void startService() throws IOException {
        service = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        answer("/tickets", 200, "{\"total\":7,\"issues\":[1,2,3,4,5,6,7],\"note\":\"" + "x".repeat(300) + "\"}");
        answer("/page", 200, "<html>Sign in</html>");
        answer("/broken", 500, "{}");
        service.start();
    }

    @AfterEach
    void stopService() {
        service.stop(0);
    }

    @Test
    void theListNeedsASessionAndOffersCreateOnlyToSomeoneWhoMay() {
        expectProblem(signedIn.anonymous().get().uri("/api/endpoints").exchange(), ProblemType.AUTHENTICATION_REQUIRED);
        assertThat(links(SignedInClients.BOB)).isNull();
        assertThat(links(SignedInClients.ALICE)).as("Org Admin").contains("rel=\"arm:create\"");
        assertThat(links(SignedInClients.ERIN)).as("Capability Admin").contains("rel=\"arm:create\"");
    }

    @Test
    void aTestAnswersAShortVersionOfWhatTheEndpointSaidAndSavesNothing() {
        JsonNode tested = GadgetDataApiTest.body(test("", "/tickets", "header", "s3cret"));

        assertThat(tested.get("@type").asString()).isEqualTo("EndpointTest");
        assertThat(tested.at("/value/total").asInt()).isEqualTo(7);
        assertThat(tested.at("/value/issues").size()).isEqualTo(Shortener.MAX_ENTRIES);
        assertThat(tested.at("/value/note").asString()).hasSize(Shortener.MAX_TEXT + 1);
        assertThat(tested.get("shortened").asBoolean()).isTrue();
        assertThat(lastApiKey.get()).isEqualTo("s3cret");
        assertThat(signedIn.as(SignedInClients.ERIN).get().uri("/api/endpoints").exchange().expectBody(String.class)
                .returnResult().getResponseBody()).doesNotContain("Tickets");
    }

    @Test
    void aTestOfASavedEndpointUsesItsCredentialWhenNoneIsGiven() {
        String id = GadgetDataApiTest.body(signedIn.as(SignedInClients.ERIN).post().uri("/api/endpoints")
                .contentType(MediaType.APPLICATION_JSON).body(endpoint("/tickets", "header", "saved")).exchange())
                .get("id").asString();
        test("?id=" + id, "/tickets", "header", "").expectStatus().isOk();
        assertThat(lastApiKey.get()).isEqualTo("saved");
        signedIn.as(SignedInClients.ERIN).delete().uri("/api/endpoints/" + id).exchange().expectStatus().isNoContent();
    }

    @Test
    void aTestSaysWhyTheEndpointCannotBeRead() {
        expectProblem(test("", "/broken", "none", ""), ProblemType.DATA_SOURCE_UNAVAILABLE)
                .jsonPath("$.detail").isEqualTo("The endpoint 'Tickets' answered 500.");
        expectProblem(test("", "/page", "none", ""), ProblemType.DATA_SOURCE_UNAVAILABLE)
                .jsonPath("$.detail").isEqualTo("The endpoint 'Tickets' did not answer with JSON.");
        expectProblem(signedIn.as(SignedInClients.ERIN).post().uri("/api/endpoints/test")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\":\"Metadata\",\"address\":\"http://169.254.169.254/latest\",\"authType\":\"none\"}").exchange(),
                ProblemType.DATA_SOURCE_INVALID);
    }

    @Test
    void someoneWhoMayNotChangeEndpointsMayNotTestOne() {
        expectProblem(signedIn.as(SignedInClients.BOB).post().uri("/api/endpoints/test").contentType(MediaType.APPLICATION_JSON)
                .body(endpoint("/tickets", "none", "")).exchange(), ProblemType.NOT_PERMITTED);
        assertThat(lastApiKey.get()).isNull();
    }

    @Test
    void anEndpointIsItsOrganizationsAlone() {
        JsonNode created = create("/tickets", "header", "s3cret");
        String id = created.get("id").asString();
        assertThat(created.at("/_links/arm:configure/href").asString()).isEqualTo("/api/endpoints/" + id);
        assertThat(created.toString()).doesNotContain("s3cret");
        assertThat(list(SignedInClients.BOB)).contains(id).doesNotContain("arm:configure");

        RestTestClient carol = signedIn.as(SignedInClients.CAROL);
        assertThat(list(SignedInClients.CAROL)).doesNotContain(id);
        expectProblem(carol.put().uri("/api/endpoints/" + id).contentType(MediaType.APPLICATION_JSON)
                .body(endpoint("/tickets", "header", "")).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(carol.delete().uri("/api/endpoints/" + id).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(carol.post().uri("/dataset").contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\":\"Theirs\",\"endpoint\":{\"id\":\"" + id + "\"},\"shape\":\"rows\"}").exchange(),
                ProblemType.INVALID_REQUEST);

        JsonNode board = GadgetDataApiTest.body(carol.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\": \"Theirs\", \"rows\": [{\"structure\": \"one_col\"}]}").exchange());
        JsonNode gadget = GadgetDataApiTest.body(carol.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .body("{\"@type\":\"TableGadget\",\"board\":{\"id\":\"" + board.get("id").asString()
                        + "\"},\"row\":{\"id\":\"" + board.at("/rows/0/id").asString() + "\"},\"properties\":{\"dataSource\":"
                        + "{\"@type\":\"RestSource\",\"endpoint\":{\"id\":\"" + id + "\"}}}}").exchange());
        expectProblem(carol.get().uri(gadget.get("href").asString() + "/data").exchange(), ProblemType.DATA_SOURCE_INVALID)
                .jsonPath("$.errors[0].detail").isEqualTo("there is no endpoint '" + id + "'.");
        assertThat(lastApiKey.get()).isNull();
        remove(id);
    }

    @Test
    void aSavedCredentialStaysWithTheServiceItWasGivenFor() {
        String id = create("/tickets", "header", "saved").get("id").asString();
        String elsewhere = endpoint("/tickets", "header", "").replace("127.0.0.1", "localhost");

        expectProblem(signedIn.as(SignedInClients.ERIN).post().uri("/api/endpoints/test?id=" + id)
                .contentType(MediaType.APPLICATION_JSON).body(elsewhere).exchange(), ProblemType.INVALID_REQUEST);
        expectProblem(update(id, elsewhere), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/credentialValue");
        assertThat(lastApiKey.get()).isNull();

        update(id, endpoint("/broken", "header", "")).expectStatus().isOk();
        test("?id=" + id, "/tickets", "header", "").expectStatus().isOk();
        assertThat(lastApiKey.get()).as("another path of the same service").isEqualTo("saved");

        update(id, endpoint("/tickets", "none", "")).expectStatus().isOk();
        update(id, endpoint("/tickets", "header", "")).expectStatus().isOk();
        lastApiKey.set(null);
        test("?id=" + id, "/tickets", "header", "").expectStatus().isOk();
        assertThat(lastApiKey.get()).as("choosing none forgets it").isNull();
        remove(id);
    }

    @Test
    void anEndpointNeedsANameAnAddressAndAKnownAuthentication() {
        expectProblem(signedIn.as(SignedInClients.ERIN).post().uri("/api/endpoints").contentType(MediaType.APPLICATION_JSON)
                .body("{\"authType\":\"carrier-pigeon\"}").exchange(), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors.length()").isEqualTo(3);
    }

    @Test
    void aCapabilitysEndpointIsForEveryOrganizationAndChangesOnlyWithIt() {
        JsonNode contributed = null;
        for (JsonNode endpoint : tree(SignedInClients.CAROL)) {
            if (endpoint.toString().contains("\"facet\":\"capability\"")) {
                contributed = endpoint;
            }
        }
        assertThat(contributed).isNotNull();
        assertThat(contributed.get("_links").isEmpty()).isTrue();
        expectProblem(update(contributed.get("id").asString(), endpoint("/tickets", "none", "")), ProblemType.NOT_PERMITTED);
        expectProblem(signedIn.as(SignedInClients.ERIN).delete().uri("/api/endpoints/" + contributed.get("id").asString())
                .exchange(), ProblemType.NOT_PERMITTED);
    }

    private JsonNode create(String path, String authType, String secret) {
        return GadgetDataApiTest.body(signedIn.as(SignedInClients.ERIN).post().uri("/api/endpoints")
                .contentType(MediaType.APPLICATION_JSON).body(endpoint(path, authType, secret)).exchange());
    }

    private RestTestClient.ResponseSpec update(String id, String body) {
        return signedIn.as(SignedInClients.ERIN).put().uri("/api/endpoints/" + id).contentType(MediaType.APPLICATION_JSON)
                .body(body).exchange();
    }

    private void remove(String id) {
        signedIn.as(SignedInClients.ERIN).delete().uri("/api/endpoints/" + id).exchange().expectStatus().isNoContent();
    }

    private JsonNode tree(String person) {
        return GadgetDataApiTest.body(signedIn.as(person).get().uri("/api/endpoints").exchange());
    }

    private String list(String person) {
        return tree(person).toString();
    }

    private void answer(String path, int status, String text) {
        service.createContext(path, exchange -> {
            lastApiKey.set(exchange.getRequestHeaders().getFirst("X-Api-Key"));
            byte[] body = text.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
    }

    private String links(String person) {
        return signedIn.as(person).get().uri("/api/endpoints").exchange().expectStatus().isOk().returnResult(String.class)
                .getResponseHeaders().getFirst(HttpHeaders.LINK);
    }

    private RestTestClient.ResponseSpec test(String query, String path, String authType, String secret) {
        return signedIn.as(SignedInClients.ERIN).post().uri("/api/endpoints/test" + query)
                .contentType(MediaType.APPLICATION_JSON).body(endpoint(path, authType, secret)).exchange();
    }

    private String endpoint(String path, String authType, String secret) {
        return "{\"name\":\"Tickets\",\"address\":\"http://127.0.0.1:" + service.getAddress().getPort() + path
                + "\",\"authType\":\"" + authType + "\",\"authHeaderName\":\"X-Api-Key\",\"credentialValue\":\"" + secret + "\"}";
    }
}
