package com.addf.backend.armature.demo;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.addf.backend.armature.datasource.ExternalDataChanged;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The demo services (SPEC-INC-04, 04b): Alice's <em>Customer services</em> board reads all four over
 * HTTP through {@code RestSource}, and moving the scenario changes what the gadgets read. A real port,
 * because {@code RestSource} calls the services the way it would call any outside system.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
@RecordApplicationEvents
class DemoServicesTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DemoScenario scenario;

    @Autowired
    private ApplicationEvents events;

    private RestTestClient alice;
    private RestTestClient anybody;

    @BeforeEach
    void clients() {
        SignedInClients signedIn = new SignedInClients(context);
        alice = signedIn.as(SignedInClients.ALICE);
        anybody = signedIn.anonymous();
    }

    @AfterEach
    void backToNormal() {
        scenario.move(DemoStep.NORMAL);
    }

    @Test
    void aliceHasABoardThatReadsAllFourServices() {
        JsonNode stat = data("Site speed");
        assertThat(stat.get("value").asString()).isEqualTo("Good");
        assertThat(stat.get("label").asString()).isEqualTo("Online store");
        assertThat(data("Visitors by day (thousands)")).hasSize(7);
        assertThat(data("Servers").get(0).toString())
                .isEqualTo("{\"name\":\"Web server 1\",\"role\":\"Web\",\"scaling\":\"Always on\",\"state\":\"running\"}");
        assertThat(data("Charges by service (USD)").values().stream().map(row -> row.get("name").asString()).toList())
                .containsExactly("Website hosting", "Content delivery", "Backups");
    }

    @Test
    void movingTheScenarioChangesWhatTheGadgetsReadAndSaysWhichServicesChanged() {
        anybody.post().uri("/demo/scenario/slowdown").exchange().expectStatus().isOk();

        assertThat(data("Site speed").get("value").asString()).isEqualTo("Slow");
        assertThat(data("Visitors by day (thousands)").get(8).get("value").asDouble()).isEqualTo(21.7);
        assertThat(data("Servers").get(3).get("scaling").asString()).isEqualTo("Added Dec 8");
        // Hosting tells Armature through its hub's webhook since INC-09a (CapabilityWebhooksTest), not from inside.
        assertThat(events.stream(ExternalDataChanged.class).map(ExternalDataChanged::address).toList())
                .containsExactly("/demo/traffic", "/demo/servers");

        events.clear();
        anybody.post().uri("/demo/scenario/billed").exchange().expectStatus().isOk();
        assertThat(data("Charges by service (USD)").values().stream().map(row -> row.get("name").asString()).toList())
                .contains("Extra servers");
        assertThat(events.stream(ExternalDataChanged.class).map(ExternalDataChanged::address).toList())
                .contains("/demo/billing");
    }

    @Test
    void everyItemNamesItselfAndItsHrefReadsIt() {
        anybody.post().uri("/demo/scenario/credited").exchange().expectStatus().isOk();
        for (String collection : List.of("/demo/hosting/site", "/demo/hosting/incident", "/demo/traffic/site", "/demo/traffic/day",
                "/demo/servers/server", "/demo/billing/bill", "/demo/billing/charge", "/demo/volunteers/drive",
                "/demo/volunteers/shift", "/demo/volunteers/driver")) {
            JsonNode items = body(anybody.get().uri(collection).exchange());
            assertThat(items.size()).as(collection).isPositive();
            for (JsonNode item : items) {
                assertThat(item.has("id") && item.has("href") && item.has("@type")).as(collection).isTrue();
                assertThat(body(anybody.get().uri(item.get("href").asString()).exchange()).get("id").asString())
                        .isEqualTo(item.get("id").asString());
            }
        }
        assertThat(body(anybody.get().uri("/demo/billing/bill").exchange()).get(0).get("amount")
                .get("value").asDouble()).isEqualTo(170.0);
    }

    @Test
    void aSupportTicketCanBeOpened() {
        var created = anybody.post().uri("/demo/hosting/ticket").contentType(MediaType.APPLICATION_JSON)
                .body("{\"description\":\"Pages are slow since 9 AM\"}").exchange();
        created.expectStatus().isCreated();
        assertThat(body(created).get("status").asString()).isEqualTo("acknowledged");
        expectProblem(anybody.post().uri("/demo/hosting/ticket").contentType(MediaType.APPLICATION_JSON)
                .body("{}").exchange(), ProblemType.INVALID_REQUEST);
    }

    @Test
    void anUnknownStepIsRefusedWithTheStepsThereAre() {
        expectProblem(anybody.post().uri("/demo/scenario/meltdown").exchange(), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/step");
        assertThat(body(anybody.get().uri("/demo/scenario").exchange()).get("step").asString()).isEqualTo("normal");
    }

    /** The value of the gadget with this title on Alice's demo board, read through its arm:data link. */
    private JsonNode data(String title) {
        JsonNode board = body(alice.get().uri("/board?title=Customer services").exchange()).get(0);
        JsonNode gadgets = body(alice.get().uri("/gadgetInstance?board.id={id}", board.get("id").asString()).exchange());
        for (JsonNode gadget : gadgets) {
            if (gadget.get("title").asString().equals(title)) {
                return body(alice.get().uri(gadget.get("_links").get("arm:data").get("href").asString()).exchange())
                        .get("value");
            }
        }
        throw new AssertionError("no gadget titled " + title);
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return JSON.readTree(response.expectBody(String.class).returnResult().getResponseBody());
    }
}
