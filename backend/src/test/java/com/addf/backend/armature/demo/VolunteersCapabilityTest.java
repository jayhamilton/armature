package com.addf.backend.armature.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;

import com.addf.backend.armature.agent.AgentToolCallRecorder;
import com.addf.backend.armature.agent.AgentTools;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.SignedInClients;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The Volunteers capability (SPEC-INC-19): a coordinator's question about a food drive is answered from the same
 * installation as the online store's, by a folder that adds a manifest and its help. A real port, because the data views
 * read the service over HTTP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class VolunteersCapabilityTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String QUESTION = "Are we covered for Saturday's food drive?";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AgentTools tools;

    @Autowired
    private ActorResolver actors;

    private SignedInClients signedIn;
    private RestTestClient alice;

    @BeforeEach
    void alice() {
        signedIn = new SignedInClients(context);
        alice = signedIn.as(SignedInClients.ALICE);
    }

    @Test
    void theQuestionIsAnsweredWithThePlacesFilledAndWhoIsNeeded() {
        JsonNode answer = answer("drive-places");
        assertThat(answer.at("/gadget/type").asString()).isEqualTo("StatisticComponent");
        assertThat(answer.at("/value/value").asString()).isEqualTo("22 of 24");
        assertThat(answer.at("/value/label").asString()).isEqualTo("Saturday food drive");
        assertThat(answer.at("/value/caption").asString()).isEqualTo("2 drivers needed at 1 pm");
    }

    @Test
    void theShiftsShowWhereTheTwoPlacesAreOpenAndTheDriversWhoCouldFillThem() {
        JsonNode shifts = answer("volunteer-shifts").get("value");
        assertThat(shifts).hasSize(4);
        assertThat(shifts.get(3).toString())
                .isEqualTo("{\"time\":\"1 pm\",\"shift\":\"Delivery\",\"filled\":2,\"needed\":4}");

        JsonNode drivers = answer("drivers-to-ask").get("value");
        assertThat(drivers.values().stream().map(driver -> driver.get("name").asString()).toList())
                .containsExactly("Dana", "Luis", "Mei");
    }

    @Test
    void itsGadgetsAreInTheLibraryWithTheirDataAndHelp() {
        JsonNode types = body(alice.get().uri("/gadgetType?capability=volunteers").exchange());
        assertThat(types.values().stream().map(type -> type.get("id").asString()).toList())
                .containsExactlyInAnyOrder("PlacesFilledGadget", "VolunteerShiftsGadget", "DriversToAskGadget");
        for (JsonNode type : types) {
            assertThat(type.at("/dataSource/endpoint/id").asString()).isEqualTo("demo-volunteers");
            alice.get().uri("/help/" + type.get("helpTopic").asString()).exchange().expectStatus().isOk();
        }
    }

    /** The answer the assistant's tool makes from a data view, read back through its link. */
    private JsonNode answer(String view) {
        Actor actor = actors.resolve(signedIn.userId(SignedInClients.ALICE), Map.of()).orElseThrow();
        Map<String, Object> values = new HashMap<>();
        values.put(AgentTools.RECORDER_KEY, new AgentToolCallRecorder());
        values.put(AgentTools.ACTOR_KEY, actor);
        JsonNode result = JSON.readTree(tools.answerWithGadget(QUESTION, view, null, null, new ToolContext(values)));
        return body(alice.get().uri(result.get("answer").asString()).exchange());
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return JSON.readTree(response.expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody());
    }
}
