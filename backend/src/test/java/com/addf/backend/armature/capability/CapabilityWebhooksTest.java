package com.addf.backend.armature.capability;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import com.addf.backend.armature.datasource.ExternalDataChanged;
import com.addf.backend.armature.datasource.WebhookSignature;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;

/**
 * Events in (SPEC-INC-09, 09a): Armature subscribes at the Hosting service's hub when it starts, and its listener takes
 * only calls signed with the secret it gave that hub, of a type the manifest declares, fitting the declared schema.
 * A real port, because the hub is reached over HTTP like any service's.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
@Import(CapabilityWebhooksTest.Received.class)
class CapabilityWebhooksTest {

    private static final String LISTENER = "/listener/capability/hosting";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private CapabilityWebhooks webhooks;

    @Autowired
    private Received received;

    private SignedInClients signedIn;
    private RestTestClient anyone;

    @BeforeEach
    void clients() {
        signedIn = new SignedInClients(context);
        anyone = signedIn.anonymous();
        received.events.clear();
    }

    @Test
    void armatureSubscribesAtTheHostingHubWithItsCallback() {
        JsonNode subscriptions = anyone.get().uri("/demo/hosting/hub").exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(subscriptions).hasSize(1);
        assertThat(subscriptions.at("/0/callback").asString()).endsWith(LISTENER);
        assertThat(subscriptions.at("/0/query").asString())
                .isEqualTo("eventType=site.changed,site.recovered,site.slowed");
        assertThat(subscriptions.at("/0/secret").isMissingNode()).isTrue();
    }

    @Test
    void aSignedDeclaredEventIsTakenOnceAndMarksTheEndpointChanged() {
        String body = event(UUID.randomUUID().toString(), "site.slowed", "Slow");

        send(body, sign(body)).expectStatus().isNoContent();
        send(body, sign(body)).expectStatus().isNoContent();

        List<CapabilityEventReceived> taken = received.events.stream()
                .filter(CapabilityEventReceived.class::isInstance).map(CapabilityEventReceived.class::cast).toList();
        assertThat(taken).singleElement().satisfies(event -> {
            assertThat(event.subject()).isEqualTo("hosting");
            assertThat(event.eventType()).isEqualTo("site.slowed");
            assertThat(event.affects()).containsExactly("/demo/hosting");
        });
        assertThat(received.events).contains(new ExternalDataChanged("/demo/hosting"));
    }

    @Test
    void anEventActivatesACapabilityThatListensForIt() {
        RestTestClient erin = signedIn.as(SignedInClients.ERIN);
        erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON).body("""
                {"@type":"CapabilityManifest","id":"slowdown-desk","publisher":"test","version":"1.0.0",
                 "displayName":"Slowdown desk","engines":{"armature":"^1.3.0"},
                 "activationEvents":["onEvent:site.slowed"]}""").exchange().expectStatus().isCreated();
        String body = event(UUID.randomUUID().toString(), "site.slowed", "Slow");

        send(body, sign(body)).expectStatus().isNoContent();

        JsonNode desk = erin.get().uri("/capability/slowdown-desk").exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(desk.get("state").asString()).isEqualTo("ACTIVE");
        erin.post().uri("/capability/slowdown-desk/disable").exchange().expectStatus().isOk();
        erin.delete().uri("/capability/slowdown-desk").exchange().expectStatus().isNoContent();
    }

    @Test
    @ProducesProblem("webhook-signature-invalid")
    void anUnsignedOrForgedCallIsRefused() {
        String body = event(UUID.randomUUID().toString(), "site.slowed", "Slow");

        expectProblem(send(body, Map.of()), ProblemType.WEBHOOK_SIGNATURE_INVALID);
        expectProblem(send(body, WebhookSignature.headers(WebhookSignature.newSecret(), "m-1",
                Instant.now(), body)), ProblemType.WEBHOOK_SIGNATURE_INVALID);
        String old = event(UUID.randomUUID().toString(), "site.slowed", "Slow");
        expectProblem(send(old, WebhookSignature.headers(secret(), "m-2",
                Instant.now().minus(Duration.ofMinutes(10)), old)), ProblemType.WEBHOOK_SIGNATURE_INVALID);
        expectProblem(send(body, sign(body), LISTENER.replace("hosting", "billing")),
                ProblemType.WEBHOOK_SIGNATURE_INVALID);
        assertThat(received.events).isEmpty();
    }

    @Test
    void anUndeclaredTypeOrAnEventThatMissesItsSchemaIsRefused() {
        String undeclared = event(UUID.randomUUID().toString(), "site.lost", "Slow");
        expectProblem(send(undeclared, sign(undeclared)), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/eventType");

        String misfit = event(UUID.randomUUID().toString(), "site.slowed", "Unplugged");
        expectProblem(send(misfit, sign(misfit)), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/event");
        assertThat(received.events).isEmpty();
    }

    @Test
    void disablingTheCapabilityUnsubscribesAndEnablingSubscribesAgain() throws InterruptedException {
        RestTestClient erin = signedIn.as(SignedInClients.ERIN);
        erin.post().uri("/capability/hosting/disable").exchange().expectStatus().isOk();
        eventually(() -> !webhooks.subscribed("hosting") && hubSubscriptions() == 0);

        erin.post().uri("/capability/hosting/enable").exchange().expectStatus().isOk();
        eventually(() -> webhooks.subscribed("hosting") && hubSubscriptions() == 1);
    }

    private int hubSubscriptions() {
        return anyone.get().uri("/demo/hosting/hub").exchange().expectStatus().isOk().expectBody(JsonNode.class)
                .returnResult().getResponseBody().size();
    }

    private RestTestClient.ResponseSpec send(String body, Map<String, String> headers) {
        return send(body, headers, LISTENER);
    }

    private RestTestClient.ResponseSpec send(String body, Map<String, String> headers, String listener) {
        return anyone.post().uri(listener).contentType(MediaType.APPLICATION_JSON)
                .headers(http -> headers.forEach(http::set)).body(body).exchange();
    }

    private Map<String, String> sign(String body) {
        return WebhookSignature.headers(secret(), "msg-" + UUID.randomUUID(), Instant.now(), body);
    }

    private String secret() {
        return webhooks.secret("hosting").orElseThrow();
    }

    private static String event(String eventId, String type, String health) {
        return """
                {"eventId":"%s","eventTime":"2026-12-26T14:00:00Z","eventType":"%s",
                 "event":{"site":{"id":"site-001","href":"/demo/hosting/site/site-001","health":"%s"}}}"""
                .formatted(eventId, type, health);
    }

    private static void eventually(BooleanSupplier holds) throws InterruptedException {
        Instant until = Instant.now().plus(Duration.ofSeconds(10));
        while (!holds.getAsBoolean()) {
            if (Instant.now().isAfter(until)) {
                throw new AssertionError("It never held.");
            }
            Thread.sleep(100);
        }
    }

    /** Collects what the listener publishes. */
    @TestConfiguration
    static class Received {

        final List<Object> events = new CopyOnWriteArrayList<>();

        @EventListener
        void capabilityEvent(CapabilityEventReceived event) {
            events.add(event);
        }

        @EventListener
        void dataChanged(ExternalDataChanged event) {
            events.add(event);
        }
    }
}
