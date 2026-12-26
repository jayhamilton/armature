package com.addf.backend.armature.hub;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import com.addf.backend.armature.datasource.WebhookSignature;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Events out (SPEC-INC-09, 09b): a subscriber at {@code /hub} receives Armature's events as signed CloudEvents, only
 * about what it may read. A real port, so deliveries travel over HTTP to a callback served by the test itself.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = { "spring.ai.ollama.init.pull-model-strategy=never", "armature.hub.retry-delays=PT0.1S" })
@Import(HubApiTest.Callbacks.class)
class HubApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private Callbacks callbacks;

    private RestTestClient alice;
    private RestTestClient carol;

    @BeforeEach
    void clients() {
        SignedInClients signedIn = new SignedInClients(context);
        alice = signedIn.as(SignedInClients.ALICE);
        carol = signedIn.as(SignedInClients.CAROL);
        callbacks.received.clear();
    }

    @Test
    void aSubscriberGetsASignedCloudEventAboutABoardItMayRead() throws InterruptedException {
        JsonNode subscription = subscribe(alice, "/hub-test/callback/alice", "eventType=dev.armature.board.published");
        String secret = subscription.get("secret").asString();
        assertThat(secret).startsWith("whsec_");
        subscribe(carol, "/hub-test/callback/carol", "eventType=dev.armature.board.published");

        String boardId = publishedBoard();

        Delivery delivery = eventually("alice");
        JsonNode cloudEvent = JSON.readTree(delivery.body());
        assertThat(cloudEvent.get("specversion").asString()).isEqualTo("1.0");
        assertThat(cloudEvent.get("type").asString()).isEqualTo("dev.armature.board.published");
        assertThat(cloudEvent.get("source").asString()).isEqualTo("/armature/board");
        assertThat(cloudEvent.get("subject").asString()).isEqualTo(boardId);
        assertThat(cloudEvent.get("dataschema").asString()).endsWith("/dev.armature.board.published.v1.schema.json");
        assertThat(cloudEvent.at("/data/to").asString()).isEqualTo("PUBLISHED");
        assertThat(delivery.contentType()).startsWith("application/cloudevents+json");
        assertThat(delivery.id()).isEqualTo(cloudEvent.get("id").asString());
        assertThat(WebhookSignature.verifies(secret, delivery.id(), delivery.timestamp(), delivery.signature(),
                delivery.body(), Instant.now())).isTrue();

        JsonNode read = alice.get().uri(subscription.get("href").asString()).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(read.has("secret")).isFalse();
        Thread.sleep(500);
        assertThat(callbacks.to("carol")).as("Carol may not read Alice's board").isEmpty();
    }

    @Test
    void aSubscriptionIsItsMakersAndStopsWhenRemoved() throws InterruptedException {
        JsonNode subscription = subscribe(alice, "/hub-test/callback/alice", "");
        String href = subscription.get("href").asString();
        assertThat(subscription.get("query").asString()).isEmpty();
        expectProblem(carol.get().uri(href).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(carol.delete().uri(href).exchange(), ProblemType.RESOURCE_NOT_FOUND);

        alice.delete().uri(href).exchange().expectStatus().isNoContent();
        publishedBoard();
        Thread.sleep(500);
        assertThat(callbacks.to("alice")).isEmpty();
        assertThat(alice.get().uri("/hub").exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult()
                .getResponseBody()).isEmpty();
    }

    @Test
    void theLastDeliveryIsKept() throws InterruptedException {
        JsonNode subscription = subscribe(alice, "/hub-test/refuse", "eventType=dev.armature.board.published");
        publishedBoard();
        Instant until = Instant.now().plus(Duration.ofSeconds(10));
        JsonNode read;
        do {
            Thread.sleep(100);
            read = alice.get().uri(subscription.get("href").asString()).exchange().expectStatus().isOk()
                    .expectBody(JsonNode.class).returnResult().getResponseBody();
        } while (!read.has("lastDelivery") && Instant.now().isBefore(until));
        assertThat(read.at("/lastDelivery/status").asInt()).isEqualTo(503);
        assertThat(read.at("/lastDelivery/attempts").asInt()).isEqualTo(2);
        assertThat(read.at("/lastDelivery/succeeded").asBoolean()).isFalse();
        alice.delete().uri(subscription.get("href").asString()).exchange().expectStatus().isNoContent();
    }

    @Test
    void aCallbackArmatureMayNotReachOrAnUnknownTypeIsRefused() {
        expectProblem(alice.post().uri("/hub").contentType(MediaType.APPLICATION_JSON)
                .body("{\"callback\":\"http://169.254.169.254/latest\"}").exchange(), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/callback");
        expectProblem(alice.post().uri("/hub").contentType(MediaType.APPLICATION_JSON)
                .body("{\"callback\":\"/hub-test/callback/alice\",\"query\":\"eventType=dev.armature.board.renamed\"}")
                .exchange(), ProblemType.INVALID_REQUEST).jsonPath("$.errors[0].pointer").isEqualTo("/query");
    }

    private JsonNode subscribe(RestTestClient as, String callback, String query) {
        return as.post().uri("/hub").contentType(MediaType.APPLICATION_JSON)
                .body(JSON.writeValueAsString(Map.of("callback", callback, "query", query))).exchange()
                .expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    private String publishedBoard() {
        JsonNode board = alice.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Hub test\",\"description\":\"hub\"}").exchange().expectStatus().isCreated()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        alice.post().uri(board.get("href").asString() + "/publish").header("If-Match", "\"1\"").exchange()
                .expectStatus().isOk();
        return board.get("id").asString();
    }

    private Delivery eventually(String who) throws InterruptedException {
        Instant until = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(until)) {
            List<Delivery> deliveries = callbacks.to(who);
            if (!deliveries.isEmpty()) {
                return deliveries.getFirst();
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Nothing was delivered to " + who);
    }

    record Delivery(String who, String id, String timestamp, String signature, String contentType, String body) {
    }

    /** The subscribers' side: callbacks that keep what they receive, and one that always refuses. */
    @TestConfiguration
    @RestController
    static class Callbacks {

        final List<Delivery> received = new CopyOnWriteArrayList<>();

        List<Delivery> to(String who) {
            return received.stream().filter(delivery -> delivery.who().equals(who)).toList();
        }

        @PostMapping("/hub-test/callback/{who}")
        ResponseEntity<Void> callback(@PathVariable String who, @RequestHeader(WebhookSignature.ID) String id,
                @RequestHeader(WebhookSignature.TIMESTAMP) String timestamp,
                @RequestHeader(WebhookSignature.SIGNATURE) String signature,
                @RequestHeader(HttpHeaders.CONTENT_TYPE) String contentType, @RequestBody String body) {
            received.add(new Delivery(who, id, timestamp, signature, contentType, body));
            return ResponseEntity.noContent().build();
        }

        @PostMapping("/hub-test/refuse")
        ResponseEntity<Void> refuse() {
            return ResponseEntity.status(503).build();
        }
    }
}
