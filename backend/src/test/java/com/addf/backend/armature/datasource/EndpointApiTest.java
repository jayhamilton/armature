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
        assertThat(links(SignedInClients.ALICE)).isNull();
        assertThat(links(SignedInClients.ERIN)).contains("rel=\"arm:create\"");
    }

    @Test
    void aTestAnswersAShortVersionOfWhatTheEndpointSaidAndSavesNothing() {
        JsonNode tested = GadgetDataApiTest.body(test("", "/tickets", "header", "s3cret"));

        assertThat(tested.get("@type").asString()).isEqualTo("EndpointTest");
        assertThat(tested.at("/value/total").asInt()).isEqualTo(7);
        assertThat(tested.at("/value/issues").size()).isEqualTo(EndpointTester.MAX_ENTRIES);
        assertThat(tested.at("/value/note").asString()).hasSize(EndpointTester.MAX_TEXT + 1);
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
        expectProblem(client.post().uri("/api/endpoints/test").contentType(MediaType.APPLICATION_JSON)
                .body(endpoint("/tickets", "none", "")).exchange(), ProblemType.NOT_PERMITTED);
        assertThat(lastApiKey.get()).isNull();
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
