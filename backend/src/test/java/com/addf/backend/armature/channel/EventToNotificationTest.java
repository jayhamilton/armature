package com.addf.backend.armature.channel;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import com.addf.backend.armature.agent.AgentToolCallRecorder;
import com.addf.backend.armature.agent.AgentTools;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The plan's INC-09 outcome, first half (SPEC-INC-09, 09c): a {@code site.slowed} event from the Hosting mock,
 * delivered by webhook, marks Alice's pinned answer stale, refreshes it, and notifies her on her preferred channel
 * (Teams, set for the demo). With an urgent only first channel, the same notice falls through. A real port, because
 * the Hosting hub calls Armature over HTTP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class EventToNotificationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AgentTools tools;

    @Autowired
    private ActorResolver actors;

    private SignedInClients signedIn;
    private RestTestClient alice;
    private JsonNode demoPreference;

    @BeforeEach
    void alice() {
        signedIn = new SignedInClients(context);
        alice = signedIn.as(SignedInClients.ALICE);
        anyone().post().uri("/demo/scenario/normal").exchange().expectStatus().isOk();
        demoPreference = alice.get().uri("/notificationPreference/me").exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    @AfterEach
    void backToNormal() {
        anyone().post().uri("/demo/scenario/normal").exchange().expectStatus().isOk();
        alice.put().uri("/notificationPreference/me").contentType(MediaType.APPLICATION_JSON)
                .body(JSON.writeValueAsString(Map.of("channels", demoPreference.get("channels")))).exchange()
                .expectStatus().isOk();
    }

    @Test
    void aDegradedConnectionReachesAliceOnTeamsWithALinkToTheBoard() throws InterruptedException {
        assertThat(demoPreference.at("/channels/0/channel").asString()).isEqualTo("teams");
        JsonNode pinned = pinHostingAnswer();
        java.util.Set<String> before = notificationIds();

        anyone().post().uri("/demo/scenario/slowdown").exchange().expectStatus().isOk();

        JsonNode notification = eventuallyNotified(pinned, before);
        assertThat(notification.get("deliveredOn")).extracting(JsonNode::asString).containsExactly("teams");
        JsonNode attempt = notification.at("/attempts/0");
        assertThat(attempt.get("outcome").asString()).isEqualTo("DELIVERED");
        assertThat(attempt.get("reason").asString()).isEqualTo("outbox");
        JsonNode card = JSON.readTree(attempt.at("/rendering/body").asString());
        assertThat(card.at("/attachments/0/contentType").asString()).isEqualTo("application/vnd.microsoft.card.adaptive");
        assertThat(card.at("/attachments/0/content/body/2/facts/0/value").asString()).isEqualTo("Slow");
        assertThat(card.at("/attachments/0/content/actions/0/url").asString())
                .endsWith("/board/" + pinned.at("/board/id").asString());
        assertThat(notification.get("summary").asString()).contains("How is my site doing?").contains("Slow");
    }

    @Test
    void anUrgentOnlyFirstChannelPassesTheNoticeToEmail() throws InterruptedException {
        alice.put().uri("/notificationPreference/me").contentType(MediaType.APPLICATION_JSON).body("""
                {"channels":[{"channel":"sms","address":"+12015550123","urgentOnly":true},
                             {"channel":"email","address":"alice@example.com"}]}""").exchange().expectStatus().isOk();
        JsonNode pinned = pinHostingAnswer();
        java.util.Set<String> before = notificationIds();

        anyone().post().uri("/demo/scenario/slowdown").exchange().expectStatus().isOk();

        JsonNode notification = eventuallyNotified(pinned, before);
        assertThat(notification.get("deliveredOn")).extracting(JsonNode::asString).containsExactly("email");
        assertThat(notification.at("/attempts/0/outcome").asString()).isEqualTo("SKIPPED");
        assertThat(notification.at("/attempts/1/rendering/mediaType").asString()).isEqualTo("text/html");
    }

    @Test
    void aPreferenceWithAnAddressItsChannelCannotUseIsRefused() {
        expectProblem(alice.put().uri("/notificationPreference/me").contentType(MediaType.APPLICATION_JSON).body("""
                {"channels":[{"channel":"sms","address":"201-555-0123"},{"channel":"pager","address":"x"}]}""")
                .exchange(), ProblemType.INVALID_REQUEST).jsonPath("$.errors[0].pointer").isEqualTo("/channels/0/address")
                .jsonPath("$.errors[1].pointer").isEqualTo("/channels/1/channel");
    }

    private JsonNode pinHostingAnswer() {
        JsonNode result = JSON.readTree(tools.answerWithGadget("How is my site doing?", "site-speed", null, null,
                toolContext()));
        return alice.post().uri(result.get("answer").asString() + "/pin").exchange().expectStatus().isCreated()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
    }

    private java.util.Set<String> notificationIds() {
        java.util.Set<String> ids = new java.util.HashSet<>();
        notifications().forEach(notification -> ids.add(notification.get("id").asString()));
        return ids;
    }

    private JsonNode notifications() {
        return alice.get().uri("/notification").exchange().expectStatus().isOk().expectBody(JsonNode.class)
                .returnResult().getResponseBody();
    }

    /**
     * Reads Alice's notifications until a new one says this pinned answer's board now reads Slow, for up to 10
     * seconds. Earlier pinned answers share the board and are told about the scenario's other moves too.
     */
    private JsonNode eventuallyNotified(JsonNode pinned, java.util.Set<String> before) throws InterruptedException {
        String board = "/board/" + pinned.at("/board/id").asString();
        Instant until = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(until)) {
            for (JsonNode notification : notifications()) {
                if (!before.contains(notification.get("id").asString())
                        && notification.at("/_links/related/href").asString().endsWith(board)
                        && notification.get("kind").asString().equals("answer.changed")
                        && notification.get("summary").asString().contains("Slow")) {
                    return notification;
                }
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Alice was never notified about " + board);
    }

    private RestTestClient anyone() {
        return signedIn.anonymous();
    }

    private ToolContext toolContext() {
        Actor actor = actors.resolve(signedIn.userId(SignedInClients.ALICE), Map.of()).orElseThrow();
        Map<String, Object> values = new HashMap<>();
        values.put(AgentTools.RECORDER_KEY, new AgentToolCallRecorder());
        values.put(AgentTools.ACTOR_KEY, actor);
        return new ToolContext(values);
    }
}
