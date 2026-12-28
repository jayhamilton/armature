package com.addf.backend.armature.channel;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The plan's INC-09 outcome, second half (SPEC-INC-09, 09d): Alice's Monday digest of her Customer services board goes
 * to Teams and email, each rendering with every gadget's value now and the link back to the live board; a digest that
 * is due is sent by the ticker. A real port, because the board's gadgets read the demo services over HTTP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class DigestApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DigestService digests;

    @Autowired
    private DigestRepository repository;

    @Autowired
    private DigestBuilder builder;

    @Autowired
    private ChannelRouter router;

    @Autowired
    private com.addf.backend.armature.identity.ActorResolver actors;

    private SignedInClients signedIn;
    private RestTestClient alice;
    private String board;

    @BeforeEach
    void alice() {
        signedIn = new SignedInClients(context);
        alice = signedIn.as(SignedInClients.ALICE);
        signedIn.anonymous().post().uri("/demo/scenario/slowdown").exchange().expectStatus().isOk();
        JsonNode boards = alice.get().uri("/board?title=Customer services").exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        board = boards.get(0).get("id").asString();
    }

    @AfterEach
    void backToNormal() {
        signedIn.anonymous().post().uri("/demo/scenario/normal").exchange().expectStatus().isOk();
    }

    @Test
    void aMondayDigestGoesToTeamsAndEmailWithEveryGadgetAndTheBoardLink() {
        JsonNode digest = create("""
                {"board":"%s","schedule":{"every":"week","day":"MONDAY","time":"08:00","zone":"America/New_York"},
                 "channels":["teams","email"]}""".formatted(board));
        assertThat(digest.at("/schedule/day").asString()).isEqualTo("MONDAY");
        assertThat(Instant.parse(digest.get("nextRun").asString()).atZone(java.time.ZoneId.of("America/New_York"))
                .getDayOfWeek()).isEqualTo(java.time.DayOfWeek.MONDAY);

        JsonNode sent = alice.post().uri(digest.at("/_links/arm:send/href").asString()).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(sent.at("/lastRun/outcome").asString()).isEqualTo("sent on teams, email");

        JsonNode notification = alice.get().uri(sent.at("/lastRun/notification/href").asString()).exchange()
                .expectStatus().isOk().expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(notification.get("kind").asString()).isEqualTo("digest");
        assertThat(notification.get("subject").asString()).isEqualTo("Customer services: your weekly digest");
        JsonNode card = JSON.readTree(notification.at("/attempts/0/rendering/body").asString());
        JsonNode facts = card.at("/attachments/0/content/body/2/facts");
        assertThat(facts.size()).isEqualTo(4);
        assertThat(facts.findValuesAsString("value")).contains("Slow");
        assertThat(card.at("/attachments/0/content/actions/0/url").asString()).endsWith("/board/" + board);
        String email = notification.at("/attempts/1/rendering/body").asString();
        assertThat(email).contains("<td>Slow</td>").contains("/board/" + board);
        assertThat(notification.at("/attempts/1/address").asString()).isEqualTo("alice@example.com");

        alice.delete().uri(digest.get("href").asString()).exchange().expectStatus().isNoContent();
    }

    @Test
    void theSameDigestRendersOnAllFourChannelsWithTheBoardLink() {
        com.addf.backend.armature.identity.Actor owner = actors.resolve(signedIn.userId(SignedInClients.ALICE),
                java.util.Map.of()).orElseThrow();
        Digest digest = new Digest("d", owner.userId(), owner.organizationId(), board, new Digest.Schedule("week",
                java.time.DayOfWeek.MONDAY, java.time.LocalTime.of(8, 0), java.time.ZoneId.of("UTC")),
                java.util.List.of(), Instant.now(), Instant.now(), null);

        Notice notice = com.addf.backend.armature.identity.ActingAs.actor(owner, () -> builder.notice(owner, digest));

        assertThat(notice.items()).extracting(Notice.Item::title).containsExactly("Site speed",
                "Visitors by day (thousands)", "Servers", "Charges by service (USD)");
        assertThat(notice.items().getFirst().value()).isEqualTo("Slow");
        for (String channel : java.util.List.of("email", "sms", "teams", "slack")) {
            Rendering rendering = router.renderer(channel).orElseThrow().render(notice);
            assertThat(rendering.body()).as(channel).contains(notice.link().href()).contains("/board/" + board);
        }
    }

    @Test
    void aDueDigestIsSentByTheTickerAndMovesOn() {
        JsonNode digest = create("""
                {"board":"%s","schedule":{"every":"day","time":"07:30","zone":"Europe/London"}}""".formatted(board));
        Digest made = repository.findById(digest.get("id").asString()).orElseThrow();
        repository.save(new Digest(made.id(), made.ownerId(), made.organizationId(), made.boardId(), made.schedule(),
                made.channels(), made.creationDate(), Instant.now().minusSeconds(60), null));

        digests.sendDue();

        JsonNode read = alice.get().uri(digest.get("href").asString()).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(read.at("/lastRun/outcome").asString()).isEqualTo("sent on teams");
        assertThat(Instant.parse(read.get("nextRun").asString())).isAfter(Instant.now());
        alice.delete().uri(digest.get("href").asString()).exchange().expectStatus().isNoContent();
    }

    @Test
    void aDigestIsItsOwnersAndOfABoardTheyMayRead() {
        RestTestClient carol = signedIn.as(SignedInClients.CAROL);
        JsonNode digest = create("""
                {"board":"%s","schedule":{"every":"day","time":"08:00","zone":"UTC"}}""".formatted(board));
        expectProblem(carol.get().uri(digest.get("href").asString()).exchange(), ProblemType.RESOURCE_NOT_FOUND);
        expectProblem(carol.post().uri("/digest").contentType(MediaType.APPLICATION_JSON).body("""
                {"board":"%s","schedule":{"every":"day","time":"08:00","zone":"UTC"}}""".formatted(board)).exchange(),
                ProblemType.RESOURCE_NOT_FOUND);
        byte[] problem = expectProblem(alice.post().uri("/digest").contentType(MediaType.APPLICATION_JSON).body("""
                {"board":"%s","schedule":{"every":"fortnight","time":"8 am","zone":"Mars/Olympus"},"channels":["pager"]}"""
                .formatted(board)).exchange(), ProblemType.INVALID_REQUEST).returnResult().getResponseBody();
        assertThat(JSON.readTree(problem).get("errors").findValuesAsString("pointer"))
                .containsExactly("/schedule/every", "/schedule/time", "/schedule/zone", "/channels/0");
        alice.delete().uri(digest.get("href").asString()).exchange().expectStatus().isNoContent();
    }

    private JsonNode create(String body) {
        return alice.post().uri("/digest").contentType(MediaType.APPLICATION_JSON).body(body).exchange()
                .expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
    }
}
