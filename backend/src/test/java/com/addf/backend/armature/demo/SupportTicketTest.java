package com.addf.backend.armature.demo;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;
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
 * The plan's INC-06 outcome for commands (SPEC-INC-06, 06c): the Hosting capability's <em>Open a support ticket</em>
 * is offered on the hosting gadget only while the site is slow, opens a ticket with the severity in
 * the capability's settings, and is never offered to someone who may not change the board. A real port, because
 * the command reaches the demo's Hosting service over HTTP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class SupportTicketTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DemoScenario scenario;

    private SignedInClients signedIn;
    private RestTestClient alice;
    private RestTestClient erin;

    @BeforeEach
    void signIn() {
        signedIn = new SignedInClients(context);
        alice = signedIn.as(SignedInClients.ALICE);
        erin = signedIn.as(SignedInClients.ERIN);
        scenario.move(DemoStep.NORMAL);
    }

    @AfterEach
    void backToNormal() {
        scenario.move(DemoStep.NORMAL);
        erin.patch().uri("/capability/hosting/configuration").contentType(MediaType.APPLICATION_JSON)
                .body("{\"hosting.ticketSeverity\":null}").exchange().expectStatus().isOk();
    }

    @Test
    @ProducesProblem("command-not-offered")
    void theSupportTicketIsOfferedOnlyWhileTheSiteIsSlow() {
        String gadget = hostingGadget();
        assertThat(commands(data(gadget))).isEmpty();
        expectProblem(alice.post().uri("/gadgetInstance/" + gadget + "/command/hosting.openTicket").exchange(),
                ProblemType.COMMAND_NOT_OFFERED);

        scenario.move(DemoStep.SLOWDOWN);
        JsonNode slow = data(gadget);
        assertThat(commands(slow)).containsExactly("hosting.openTicket");
        JsonNode link = slow.at("/_links/arm:command/0");
        assertThat(link.get("title").asString()).isEqualTo("Open a support ticket");
        assertThat(link.get("href").asString()).isEqualTo("/gadgetInstance/" + gadget + "/command/hosting.openTicket");
    }

    @Test
    void runningItOpensATicketWithTheConfiguredSeverity() {
        String gadget = hostingGadget();
        scenario.move(DemoStep.SLOWDOWN);

        JsonNode result = body(alice.post().uri("/gadgetInstance/" + gadget + "/command/hosting.openTicket").exchange());
        assertThat(result.get("@type").asString()).isEqualTo("CommandResult");
        assertThat(result.get("status").asInt()).isEqualTo(201);
        assertThat(result.at("/resource/@type").asString()).isEqualTo("Ticket");
        assertThat(result.at("/resource/severity").asString()).isEqualTo("major");
        assertThat(result.at("/resource/description").asString()).startsWith("Online store is Slow");

        JsonNode settings = body(erin.patch().uri("/capability/hosting/configuration").contentType(MediaType.APPLICATION_JSON)
                .body("{\"hosting.ticketSeverity\":\"critical\"}").exchange());
        assertThat(settings.at("/values/hosting.ticketSeverity").asString()).isEqualTo("critical");
        JsonNode critical = body(alice.post().uri("/gadgetInstance/" + gadget + "/command/hosting.openTicket").exchange());
        assertThat(critical.at("/resource/severity").asString()).isEqualTo("critical");
        assertThat(body(erin.get().uri("/capability/hosting").exchange()).get("state").asString()).isEqualTo("ACTIVE");
    }

    @Test
    @ProducesProblem("command-failed")
    void aServiceThatRefusesTheCommandIsReportedAndTheCommandGoesWithItsCapability() {
        String gadget = hostingGadget();
        erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON).body("""
                {"@type":"CapabilityManifest","id":"careless","publisher":"tests","version":"1.0.0","displayName":"Careless",
                 "engines":{"armature":"^1.0.0"},
                 "contributes":{
                   "endpoints":[{"id":"careless-hosting","address":"/demo/hosting"}],
                   "commands":[{"command":"careless.ticket","title":"Open an empty ticket",
                     "request":{"method":"POST","endpoint":"careless-hosting","path":"/ticket","body":{}}}],
                   "menus":{"gadget/header":[{"command":"careless.ticket","when":"gadget.dataSource == site-speed"}]}}}""")
                .exchange().expectStatus().isCreated();
        try {
            assertThat(commands(data(gadget))).contains("careless.ticket");
            expectProblem(alice.post().uri("/gadgetInstance/" + gadget + "/command/careless.ticket").exchange(),
                    ProblemType.COMMAND_FAILED);

            erin.post().uri("/capability/careless/disable").exchange().expectStatus().isOk();
            assertThat(commands(data(gadget))).doesNotContain("careless.ticket");
        } finally {
            erin.post().uri("/capability/careless/disable").exchange();
            erin.delete().uri("/capability/careless").exchange();
        }
    }

    @Test
    void someoneWhoMayNotChangeTheBoardIsOfferedNoCommand() {
        String gadget = hostingGadget();
        scenario.move(DemoStep.SLOWDOWN);
        String board = body(alice.get().uri("/gadgetInstance/" + gadget).exchange()).at("/board/id").asString();
        String bob = signedIn.userId(SignedInClients.BOB);
        alice.post().uri("/roleAssignment").contentType(MediaType.APPLICATION_JSON)
                .body("{\"user\":{\"id\":\"" + bob + "\"},\"role\":{\"id\":\"board-viewer\"},\"scope\":{\"@referredType\":\"Board\",\"id\":\""
                        + board + "\"}}").exchange();
        RestTestClient viewer = signedIn.as(SignedInClients.BOB);
        JsonNode data = body(viewer.get().uri("/gadgetInstance/" + gadget + "/data").exchange());
        assertThat(data.at("/value/value").asString()).isEqualTo("Slow");
        assertThat(commands(data)).isEmpty();
        expectProblem(viewer.post().uri("/gadgetInstance/" + gadget + "/command/hosting.openTicket").exchange(),
                ProblemType.NOT_PERMITTED);
    }

    /** The hosting gadget on Alice's demo board. */
    private String hostingGadget() {
        JsonNode board = body(alice.get().uri("/board?title=Customer services").exchange()).get(0);
        for (JsonNode gadget : body(alice.get().uri("/gadgetInstance?board.id={id}", board.get("id").asString()).exchange())) {
            if ("site-speed".equals(gadget.at("/properties/dataSource/view").asString(""))) {
                return gadget.get("id").asString();
            }
        }
        throw new AssertionError("no hosting gadget on the demo board");
    }

    private JsonNode data(String gadget) {
        return body(alice.get().uri("/gadgetInstance/" + gadget + "/data").exchange());
    }

    private static List<String> commands(JsonNode data) {
        List<String> names = new ArrayList<>();
        data.at("/_links/arm:command").forEach(link -> names.add(link.get("name").asString()));
        return names;
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return JSON.readTree(response.expectStatus().is2xxSuccessful().expectBody(String.class).returnResult()
                .getResponseBody());
    }
}
