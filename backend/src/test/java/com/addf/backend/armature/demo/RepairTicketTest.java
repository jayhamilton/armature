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
 * The plan's INC-06 outcome for commands (SPEC-INC-06, 06c): the Fiber capability's <em>Open a repair ticket</em>
 * is offered on the fiber gadget only while the connection is down, opens a TMF621 ticket with the severity in
 * the capability's settings, and is never offered to someone who may not change the board. A real port, because
 * the command reaches the demo's Fiber service over HTTP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class RepairTicketTest {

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
        erin.patch().uri("/capability/fiber/configuration").contentType(MediaType.APPLICATION_JSON)
                .body("{\"fiber.ticketSeverity\":null}").exchange().expectStatus().isOk();
    }

    @Test
    @ProducesProblem("command-not-offered")
    void theRepairTicketIsOfferedOnlyWhileTheFiberIsDown() {
        String gadget = fiberGadget();
        assertThat(commands(data(gadget))).isEmpty();
        expectProblem(alice.post().uri("/gadgetInstance/" + gadget + "/command/fiber.openTicket").exchange(),
                ProblemType.COMMAND_NOT_OFFERED);

        scenario.move(DemoStep.OUTAGE);
        JsonNode down = data(gadget);
        assertThat(commands(down)).containsExactly("fiber.openTicket");
        JsonNode link = down.at("/_links/arm:command/0");
        assertThat(link.get("title").asString()).isEqualTo("Open a repair ticket");
        assertThat(link.get("href").asString()).isEqualTo("/gadgetInstance/" + gadget + "/command/fiber.openTicket");
    }

    @Test
    void runningItOpensATicketWithTheConfiguredSeverity() {
        String gadget = fiberGadget();
        scenario.move(DemoStep.OUTAGE);

        JsonNode result = body(alice.post().uri("/gadgetInstance/" + gadget + "/command/fiber.openTicket").exchange());
        assertThat(result.get("@type").asString()).isEqualTo("CommandResult");
        assertThat(result.get("status").asInt()).isEqualTo(201);
        assertThat(result.at("/resource/@type").asString()).isEqualTo("TroubleTicket");
        assertThat(result.at("/resource/severity").asString()).isEqualTo("major");
        assertThat(result.at("/resource/description").asString()).startsWith("Fiber 1 Gbps, main office is Down");

        JsonNode settings = body(erin.patch().uri("/capability/fiber/configuration").contentType(MediaType.APPLICATION_JSON)
                .body("{\"fiber.ticketSeverity\":\"critical\"}").exchange());
        assertThat(settings.at("/values/fiber.ticketSeverity").asString()).isEqualTo("critical");
        JsonNode critical = body(alice.post().uri("/gadgetInstance/" + gadget + "/command/fiber.openTicket").exchange());
        assertThat(critical.at("/resource/severity").asString()).isEqualTo("critical");
        assertThat(body(erin.get().uri("/capability/fiber").exchange()).get("state").asString()).isEqualTo("ACTIVE");
    }

    @Test
    @ProducesProblem("command-failed")
    void aServiceThatRefusesTheCommandIsReportedAndTheCommandGoesWithItsCapability() {
        String gadget = fiberGadget();
        erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON).body("""
                {"@type":"CapabilityManifest","id":"careless","publisher":"tests","version":"1.0.0","displayName":"Careless",
                 "engines":{"armature":"^1.0.0"},
                 "contributes":{
                   "endpoints":[{"id":"careless-fiber","address":"/demo/fiber"}],
                   "commands":[{"command":"careless.ticket","title":"Open an empty ticket",
                     "request":{"method":"POST","endpoint":"careless-fiber","path":"/troubleTicket","body":{}}}],
                   "menus":{"gadget/header":[{"command":"careless.ticket","when":"gadget.dataSource == fiber-connection"}]}}}""")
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
        String gadget = fiberGadget();
        scenario.move(DemoStep.OUTAGE);
        String board = body(alice.get().uri("/gadgetInstance/" + gadget).exchange()).at("/board/id").asString();
        String bob = signedIn.userId(SignedInClients.BOB);
        alice.post().uri("/roleAssignment").contentType(MediaType.APPLICATION_JSON)
                .body("{\"user\":{\"id\":\"" + bob + "\"},\"role\":{\"id\":\"board-viewer\"},\"scope\":{\"@referredType\":\"Board\",\"id\":\""
                        + board + "\"}}").exchange();
        RestTestClient viewer = signedIn.as(SignedInClients.BOB);
        JsonNode data = body(viewer.get().uri("/gadgetInstance/" + gadget + "/data").exchange());
        assertThat(data.at("/value/value").asString()).isEqualTo("Down");
        assertThat(commands(data)).isEmpty();
        expectProblem(viewer.post().uri("/gadgetInstance/" + gadget + "/command/fiber.openTicket").exchange(),
                ProblemType.NOT_PERMITTED);
    }

    /** The fiber gadget on Alice's demo board. */
    private String fiberGadget() {
        JsonNode board = body(alice.get().uri("/board?title=Customer services").exchange()).get(0);
        for (JsonNode gadget : body(alice.get().uri("/gadgetInstance?board.id={id}", board.get("id").asString()).exchange())) {
            if ("fiber-connection".equals(gadget.at("/properties/dataSource/view").asString(""))) {
                return gadget.get("id").asString();
            }
        }
        throw new AssertionError("no fiber gadget on the demo board");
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
