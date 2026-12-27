package com.addf.backend.armature.capability;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.agent.AssistantAsked;
import com.addf.backend.armature.agent.AssistantSkill;
import com.addf.backend.armature.agent.AssistantSkillProvider;
import com.addf.backend.armature.agent.GadgetLibrary;
import com.addf.backend.armature.datasource.DataViewCatalog;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;
import com.addf.backend.armature.stream.BoardStreamOpened;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * What a capability contributes, and how it comes and goes (SPEC-INC-06, 06b): its gadget type in
 * {@code /gadgetType}, its data source among the data views, its help at {@code /help/capabilities/...}; a gadget
 * reading its source activates it; disabling it removes its contributions and leaves the placed gadget saying
 * why it is empty; activation events and failed activations.
 */
class CapabilityContributionsApiTest extends ApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    DataViewCatalog views;

    @Autowired
    GadgetLibrary library;

    @Autowired
    AssistantSkillProvider skills;

    @Autowired
    ApplicationEventPublisher events;

    private RestTestClient erin;
    private String id;

    @BeforeEach
    void erinManagesCapabilities() {
        erin = signedIn.as(SignedInClients.ERIN);
        id = "tide-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @Test
    @ProducesProblem("capability-unavailable")
    void aRegisteredCapabilityContributesUntilItIsDisabledAndItsPlacedGadgetSaysWhy() {
        register(manifest(id, "onAsk:" + id));
        String type = gadgetType(id);

        JsonNode contributed = body(client.get().uri("/gadgetType/" + type).exchange());
        assertThat(contributed.get("componentType").asString()).isEqualTo("StatisticComponent");
        assertThat(contributed.get("capability").asString()).isEqualTo(id);
        assertThat(contributed.get("title").asString()).isEqualTo("Tide");
        assertThat(contributed.at("/dataSource/capability").asString()).isEqualTo(id);
        assertThat(contributed.get("helpTopic").asString()).isEqualTo("capabilities/" + id + "-tide");
        assertThat(ids(body(client.get().uri("/gadgetType?capability=" + id).exchange()))).containsExactly(type);
        assertThat(views.view(id + "-level")).isPresent();
        assertThat(library.catalog()).contains(type + " (kpi)");
        String markdown = client.get().uri("/help/capabilities/" + id + "-tide").exchange().expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
        assertThat(markdown).contains("# Tide");

        String gadget = placeGadget(contributed.get("dataSource"));
        JsonNode data = body(client.get().uri("/gadgetInstance/" + gadget + "/data").exchange());
        assertThat(data.at("/value/value").asString()).isEqualTo("High");
        assertThat(state(id)).as("reading its source activates it").isEqualTo("ACTIVE");

        erin.post().uri("/capability/" + id + "/disable").exchange().expectStatus().isOk();
        client.get().uri("/gadgetType/" + type).exchange().expectStatus().isNotFound();
        client.get().uri("/help/capabilities/" + id + "-tide").exchange().expectStatus().isNotFound();
        assertThat(views.view(id + "-level")).isEmpty();
        expectProblem(client.get().uri("/gadgetInstance/" + gadget + "/data").exchange(), ProblemType.CAPABILITY_UNAVAILABLE)
                .jsonPath("$._links.capability.href").isEqualTo("/capability/" + id);
        client.get().uri("/gadgetInstance/" + gadget).exchange().expectStatus().isOk();

        erin.post().uri("/capability/" + id + "/enable").exchange().expectStatus().isOk();
        assertThat(body(client.get().uri("/gadgetInstance/" + gadget + "/data").exchange()).at("/value/value").asString())
                .isEqualTo("High");
    }

    @Test
    void aTrustedCapabilitysSkillIsOfferedWhileItIsLive() {
        ObjectNode teaching = manifest(id, "onAsk:" + id);
        teaching.put("trust", "trusted");
        ((ObjectNode) teaching.get("contributes")).set("skills", JSON.readTree("""
                [{"name":"%s-steps","words":["%s"],
                  "markdown":"---\\nname: %s-steps\\ndescription: Reads the tide.\\n---\\n\\n1. Read the tide.\\n"}]"""
                .formatted(id, id, id)));
        register(teaching);
        assertThat(skillNames()).contains(id + "-steps");
        assertThat(body(erin.get().uri("/capability/" + id).exchange()).at("/contributes/skills").asInt()).isEqualTo(1);

        erin.post().uri("/capability/" + id + "/disable").exchange().expectStatus().isOk();
        assertThat(skillNames()).doesNotContain(id + "-steps");
    }

    private List<String> skillNames() {
        return skills.skills().stream().map(AssistantSkill::name).toList();
    }

    @Test
    void activationEventsActivateTheCapabilitiesThatListForThem() {
        String asked = id;
        String opened = id + "-open";
        register(manifest(asked, "onAsk:" + asked));
        register(manifest(opened, "onBoardOpen"));

        events.publishEvent(new AssistantAsked("What is the " + asked.toUpperCase() + " doing today?"));
        assertThat(state(asked)).isEqualTo("ACTIVE");
        assertThat(state(opened)).isEqualTo("INACTIVE");

        events.publishEvent(new BoardStreamOpened("any-board"));
        assertThat(state(opened)).isEqualTo("ACTIVE");
    }

    @Test
    void aCapabilityWhoseEndpointOrDependencyFailsIsFailedWithWhyAndCanBeRetried() {
        ObjectNode unhealthy = manifest(id, "onAsk:" + id);
        ((ObjectNode) unhealthy.get("contributes")).set("endpoints", JSON.readTree(
                "[{\"id\":\"" + id + "-api\",\"address\":\"https://not-allowed.example\",\"health\":\"/status\"}]"));
        register(unhealthy);
        JsonNode failed = body(erin.post().uri("/capability/" + id + "/activate").exchange());
        assertThat(failed.get("state").asString()).isEqualTo("FAILED");
        assertThat(failed.at("/failure/type").asString()).isEqualTo("data-source-invalid");
        assertThat(failed.at("/failure/detail").asString()).contains(id + "-api");
        assertThat(failed.at("/_links/arm:retry/href").asString()).isEqualTo("/capability/" + id + "/retry");
        client.get().uri("/gadgetType/" + gadgetType(id)).exchange().expectStatus().isNotFound();

        String dependent = id + "-needs";
        ObjectNode needs = manifest(dependent, "onAsk:" + dependent);
        needs.set("capabilityDependencies", JSON.readTree("[\"" + id + "-missing\"]"));
        register(needs);
        JsonNode alone = body(erin.post().uri("/capability/" + dependent + "/activate").exchange());
        assertThat(alone.get("state").asString()).isEqualTo("FAILED");
        assertThat(alone.at("/failure/detail").asString()).contains(id + "-missing", "not registered");
    }

    @Test
    @ProducesProblem("capability-manifest-invalid")
    void aManifestCannotTakeWhatAnotherCapabilityOrTheLibraryAlreadyHas() {
        register(manifest(id, "onAsk:" + id));
        ObjectNode copy = manifest(id + "-copy", "onAsk:copy");
        ObjectNode gadget = (ObjectNode) copy.at("/contributes/gadgets/0");
        gadget.put("@type", "TableComponent");
        gadget.put("@baseType", "NoSuchComponent");
        ((ObjectNode) copy.at("/contributes/dataSources/0")).put("id", id + "-level");
        gadget.put("dataSource", id + "-level");

        byte[] problem = expectProblem(erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON)
                .body(copy.toString()).exchange(), ProblemType.CAPABILITY_MANIFEST_INVALID).returnResult().getResponseBody();
        List<String> pointers = new ArrayList<>();
        JSON.readTree(problem).get("errors").forEach(error -> pointers.add(error.get("pointer").asString()));
        assertThat(pointers).containsExactlyInAnyOrder("/contributes/dataSources/0/id", "/contributes/gadgets/0/@type",
                "/contributes/gadgets/0/@baseType");
    }

    private void register(ObjectNode manifest) {
        erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON).body(manifest.toString()).exchange()
                .expectStatus().isCreated();
    }

    private String placeGadget(JsonNode dataSource) {
        JsonNode board = body(client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Tides\",\"rows\":[{\"structure\":\"one_col\"}]}").exchange());
        ObjectNode gadget = JSON.createObjectNode();
        gadget.put("@type", "StatisticComponent");
        gadget.put("title", "Tide");
        gadget.set("board", JSON.createObjectNode().put("id", board.get("id").asString()));
        gadget.set("row", JSON.createObjectNode().put("id", board.at("/rows/0/id").asString()));
        gadget.put("column", 0);
        gadget.set("properties", JSON.createObjectNode().set("dataSource", dataSource));
        return body(client.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .header("If-Match", "\"1\"").body(gadget.toString()).exchange()).get("id").asString();
    }

    private String state(String capabilityId) {
        return body(client.get().uri("/capability/" + capabilityId).exchange()).get("state").asString();
    }

    /** A capability with one static data source, one gadget type on it, and one help page; no endpoints. */
    private static ObjectNode manifest(String capabilityId, String activationEvent) {
        return (ObjectNode) JSON.readTree("""
                {"@type":"CapabilityManifest","id":"%1$s","publisher":"tests","version":"1.0.0","displayName":"Tides",
                 "engines":{"armature":"^1.0.0"},"activationEvents":["%2$s"],
                 "contributes":{
                   "dataSources":[{"id":"%1$s-level","title":"Tide","description":"the tide now","gadgetType":"StatisticComponent",
                     "source":{"@type":"StaticJsonSource","value":{"value":"High","label":"Harbor"}}}],
                   "gadgets":[{"@type":"%3$s","@baseType":"StatisticComponent","title":"Tide","description":"The tide now.",
                     "semanticTypes":["kpi"],"dataSource":"%1$s-level","help":"tide"}],
                   "help":[{"slug":"tide","title":"Tide","markdown":"# Tide\\n\\nThe tide at the harbor."}]}}"""
                .formatted(capabilityId, activationEvent, gadgetType(capabilityId)));
    }

    private static String gadgetType(String capabilityId) {
        return "Tide" + capabilityId.replace("-", "").replace("tide", "") + "Gadget";
    }

    private static List<String> ids(JsonNode list) {
        List<String> ids = new ArrayList<>();
        list.forEach(item -> ids.add(item.get("id").asString()));
        return ids;
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return response.expectStatus().is2xxSuccessful().expectBody(JsonNode.class).returnResult().getResponseBody();
    }
}
