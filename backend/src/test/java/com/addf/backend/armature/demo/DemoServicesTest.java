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
        JsonNode stat = data("Fiber connection");
        assertThat(stat.get("value").asString()).isEqualTo("Good");
        assertThat(stat.get("label").asString()).isEqualTo("Fiber 1 Gbps, main office");
        assertThat(data("5G data usage (GB)")).hasSize(7);
        assertThat(data("Devices").get(0).toString())
                .isEqualTo("{\"name\":\"Main office router\",\"connection\":\"Fiber\",\"failover\":\"Standby\",\"firmware\":\"7.2.1\"}");
        assertThat(data("Charges by service (USD)").values().stream().map(row -> row.get("name").asString()).toList())
                .containsExactly("Fiber", "5G", "Device Management");
    }

    @Test
    void movingTheScenarioChangesWhatTheGadgetsReadAndSaysWhichServicesChanged() {
        anybody.post().uri("/demo/scenario/outage").exchange().expectStatus().isOk();

        assertThat(data("Fiber connection").get("value").asString()).isEqualTo("Down");
        assertThat(data("5G data usage (GB)").get(8).get("value").asDouble()).isEqualTo(21.7);
        assertThat(data("Devices").get(0).get("failover").asString()).isEqualTo("Active");
        // Fiber tells Armature through its hub's webhook since INC-09a (CapabilityWebhooksTest), not from inside.
        assertThat(events.stream(ExternalDataChanged.class).map(ExternalDataChanged::address).toList())
                .containsExactly("/demo/5g", "/demo/devices");

        events.clear();
        anybody.post().uri("/demo/scenario/billed").exchange().expectStatus().isOk();
        assertThat(data("Charges by service (USD)").values().stream().map(row -> row.get("name").asString()).toList())
                .contains("5G data overage");
        assertThat(events.stream(ExternalDataChanged.class).map(ExternalDataChanged::address).toList())
                .contains("/demo/billing");
    }

    @Test
    void everyItemIsTmfShapedAndItsHrefReadsIt() {
        anybody.post().uri("/demo/scenario/credited").exchange().expectStatus().isOk();
        for (String collection : List.of("/demo/fiber/service", "/demo/fiber/alarm", "/demo/5g/service", "/demo/5g/usage",
                "/demo/devices/resource", "/demo/billing/customerBill", "/demo/billing/appliedCustomerBillingRate")) {
            JsonNode items = body(anybody.get().uri(collection).exchange());
            assertThat(items.size()).as(collection).isPositive();
            for (JsonNode item : items) {
                assertThat(item.has("id") && item.has("href") && item.has("@type")).as(collection).isTrue();
                assertThat(body(anybody.get().uri(item.get("href").asString()).exchange()).get("id").asString())
                        .isEqualTo(item.get("id").asString());
            }
        }
        assertThat(body(anybody.get().uri("/demo/billing/customerBill").exchange()).get(0).get("taxExcludedAmount")
                .get("value").asDouble()).isEqualTo(170.0);
    }

    @Test
    void aRepairTicketCanBeOpened() {
        var created = anybody.post().uri("/demo/fiber/troubleTicket").contentType(MediaType.APPLICATION_JSON)
                .body("{\"description\":\"No signal since 9 AM\"}").exchange();
        created.expectStatus().isCreated();
        assertThat(body(created).get("status").asString()).isEqualTo("acknowledged");
        expectProblem(anybody.post().uri("/demo/fiber/troubleTicket").contentType(MediaType.APPLICATION_JSON)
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
