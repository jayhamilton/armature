package com.addf.backend.armature.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import com.addf.backend.armature.a2aclient.A2aPeers;
import com.addf.backend.armature.a2aclient.PeerAgentCard;
import com.addf.backend.armature.datasource.DataView;
import com.addf.backend.armature.datasource.DataViewCatalog;
import com.addf.backend.armature.identity.SignedInClients;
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
import tools.jackson.databind.node.ObjectNode;

/**
 * Armature as an A2A client (SPEC-INC-08, 08d): the demo's Support engineers agent, written with the A2A SDK alone and
 * contributed by a manifest that names only its card, becomes a data view read through {@code A2aSkillSource}; and a
 * capability whose peer agent does not answer fails to activate, saying which agent. A real port, because Armature
 * reaches the agent over HTTP as it would reach another organization's.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class A2aSkillSourceTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DataViewCatalog views;

    @Autowired
    private A2aPeers peers;

    @Autowired
    private DemoScenario scenario;

    private RestTestClient alice;
    private RestTestClient erin;
    private final List<String> registered = new ArrayList<>();

    @BeforeEach
    void signIn() {
        SignedInClients signedIn = new SignedInClients(context);
        alice = signedIn.as(SignedInClients.ALICE);
        erin = signedIn.as(SignedInClients.ERIN);
        scenario.move(DemoStep.NORMAL);
    }

    @AfterEach
    void cleanUp() {
        scenario.move(DemoStep.NORMAL);
        for (String id : registered) {
            erin.post().uri("/capability/" + id + "/disable").exchange();
            erin.delete().uri("/capability/" + id).exchange();
        }
    }

    @Test
    void thePeerAgentsCardIsReadThroughTheAllowList() {
        PeerAgentCard card = peers.card(SupportEngineersAgent.CARD);

        assertThat(card.name()).isEqualTo("Support engineers");
        assertThat(card.skills()).containsExactly("engineer-availability");
        assertThat(card.url()).endsWith(SupportEngineersAgent.PATH);
    }

    @Test
    void aDataViewReadsAPeerAgentsSkill() {
        DataView view = views.view("engineer-availability").orElseThrow();
        String gadget = placeGadget(JSON.valueToTree(view.dataSource()));

        JsonNode engineers = data(gadget).get("value");
        assertThat(engineers.findValuesAsString("name")).contains("North engineer", "South engineer", "Scaling specialist");
        assertThat(available(engineers, "North engineer")).isTrue();

        scenario.move(DemoStep.SLOWDOWN);
        assertThat(available(data(gadget).get("value"), "North engineer")).isFalse();
        assertThat(body(erin.get().uri("/capability/support-engineers").exchange()).at("/contributes/agents").asInt())
                .isEqualTo(1);
    }

    @Test
    void aCapabilityWhosePeerAgentDoesNotAnswerFailsToActivateSayingWhichAgent() {
        String id = "engineers-elsewhere";
        registered.add(id);
        erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON).body("""
                {"@type":"CapabilityManifest","id":"%s","publisher":"tests","version":"1.0.0",
                 "displayName":"Engineers elsewhere","engines":{"armature":"^1.2.0"},
                 "contributes":{"agents":[{"id":"gone","card":"/demo/a2a/nowhere/.well-known/agent-card.json"}],
                   "dataSources":[{"id":"engineers-elsewhere","title":"Engineers","description":"engineers from an agent that is gone",
                     "gadgetType":"TableComponent","source":{"@type":"A2aSkillSource","agent":"gone",
                     "skill":"engineer-availability","updateMode":"none"}}]}}""".formatted(id))
                .exchange().expectStatus().isCreated();

        JsonNode failed = body(erin.post().uri("/capability/" + id + "/activate").exchange());

        assertThat(failed.get("state").asString()).isEqualTo("FAILED");
        assertThat(failed.at("/failure/type").asString()).isEqualTo("data-source-unavailable");
        assertThat(failed.at("/failure/detail").asString()).contains("peer agent 'gone'");
    }

    @Test
    void aSourceMayNameOnlyAnAgentItsManifestDeclares() {
        erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON).body("""
                {"@type":"CapabilityManifest","id":"engineers-unknown","publisher":"tests","version":"1.0.0",
                 "displayName":"Engineers unknown","engines":{"armature":"^1.2.0"},
                 "contributes":{"dataSources":[{"id":"engineers-unknown","title":"Engineers","description":"engineers",
                   "gadgetType":"TableComponent","source":{"@type":"A2aSkillSource","agent":"nobody",
                   "skill":"engineer-availability"}}]}}""")
                .exchange().expectStatus().isEqualTo(422)
                .expectBody().jsonPath("$.errors[0].pointer").isEqualTo("/contributes/dataSources/0/source/agent");
    }

    private static boolean available(JsonNode engineers, String name) {
        for (JsonNode engineer : engineers) {
            if (engineer.get("name").asString().equals(name)) {
                return engineer.get("available").asBoolean();
            }
        }
        throw new AssertionError("no engineer " + name + " in " + engineers);
    }

    private String placeGadget(JsonNode dataSource) {
        JsonNode board = body(alice.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Engineers\",\"rows\":[{\"structure\":\"one_col\"}]}").exchange());
        ObjectNode gadget = JSON.createObjectNode();
        gadget.put("@type", "TableComponent");
        gadget.put("title", "support engineers");
        gadget.set("board", JSON.createObjectNode().put("id", board.get("id").asString()));
        gadget.set("row", JSON.createObjectNode().put("id", board.at("/rows/0/id").asString()));
        gadget.put("column", 0);
        gadget.set("properties", JSON.createObjectNode().set("dataSource", dataSource));
        return body(alice.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .header("If-Match", "\"1\"").body(gadget.toString()).exchange()).get("id").asString();
    }

    private JsonNode data(String gadget) {
        return body(alice.get().uri("/gadgetInstance/" + gadget + "/data").exchange());
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return response.expectStatus().is2xxSuccessful().expectBody(JsonNode.class).returnResult().getResponseBody();
    }
}
