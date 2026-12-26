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
import tools.jackson.databind.node.ObjectNode;

/**
 * MCP App gadgets on the server (SPEC-INC-07, 07c): Outage map's app is a gadget type drawn by {@code McpAppGadget};
 * a placed one reads the tool's result as its data and offers its app, whose HTML starts with a closed content
 * security policy; and the view's tool calls are held to the capability's trust level.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class McpAppGadgetTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;

    private RestTestClient alice;
    private RestTestClient erin;
    private final List<String> registered = new ArrayList<>();

    @BeforeEach
    void signIn() {
        SignedInClients signedIn = new SignedInClients(context);
        alice = signedIn.as(SignedInClients.ALICE);
        erin = signedIn.as(SignedInClients.ERIN);
    }

    @AfterEach
    void cleanUp() {
        for (String id : registered) {
            erin.post().uri("/capability/" + id + "/disable").exchange();
            erin.delete().uri("/capability/" + id).exchange();
        }
    }

    @Test
    void theAppIsAGadgetTypeDrawnByItsApp() {
        JsonNode type = body(alice.get().uri("/gadgetType/ShowOutageMapApp").exchange());
        assertThat(type.get("componentType").asString()).isEqualTo("McpAppGadget");
        assertThat(type.get("capability").asString()).isEqualTo("outage-map");
        assertThat(type.at("/dataSource/@type").asString()).isEqualTo("McpToolSource");
        assertThat(type.at("/dataSource/tool").asString()).isEqualTo("show_outage_map");
        assertThat(type.at("/dataSource/app").asBoolean()).isTrue();
        alice.get().uri("/gadgetType/McpAppGadget").exchange().expectStatus().isNotFound();
    }

    @Test
    @ProducesProblem("app-tool-not-allowed")
    void aPlacedAppGadgetReadsItsToolAndOffersItsSandboxedApp() {
        String gadget = place("ShowOutageMapApp");
        JsonNode data = body(alice.get().uri("/gadgetInstance/" + gadget + "/data").exchange());
        assertThat(data.at("/value/outages").isArray()).isTrue();
        String app = data.at("/_links/arm:app/href").asString();
        assertThat(app).isEqualTo("/gadgetInstance/" + gadget + "/app");

        JsonNode read = body(alice.get().uri(app).exchange());
        assertThat(read.get("trust").asString()).isEqualTo("untrusted");
        assertThat(read.get("resourceUri").asString()).isEqualTo(OutageMapServer.MAP_RESOURCE);
        assertThat(read.get("html").asString())
                .startsWith("<!DOCTYPE html>\n<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none';")
                .contains("connect-src 'none'", "ui/initialize");
        assertThat(read.get("origins")).isEmpty();
        assertThat(read.get("allowedMethods").toString()).doesNotContain("tools/call");
        assertThat(read.at("/_links/arm:app-tool").isMissingNode()).isTrue();

        expectProblem(alice.post().uri(app + "/tool").contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\":\"list_outages\",\"arguments\":{}}").exchange(), ProblemType.APP_TOOL_NOT_ALLOWED);
    }

    @Test
    void aLimitedAppCallsOnlyIncludedToolsThatRead() {
        register("outage-view", "OutageViewApp", "limited", "[\"list_outages\",\"report_outage\"]");
        String gadget = place("OutageViewApp");
        String app = "/gadgetInstance/" + gadget + "/app";
        JsonNode read = body(alice.get().uri(app).exchange());
        assertThat(read.at("/_links/arm:app-tool/href").asString()).isEqualTo(app + "/tool");
        assertThat(read.get("allowedMethods").toString()).contains("tools/call").doesNotContain("ui/open-link");

        JsonNode listed = body(callTool(app, "list_outages"));
        assertThat(listed.at("/structuredContent/outages").isArray()).isTrue();
        assertThat(listed.get("isError").asBoolean()).isFalse();
        expectProblem(callTool(app, "report_outage"), ProblemType.APP_TOOL_NOT_ALLOWED);
        expectProblem(callTool(app, "show_outage_map"), ProblemType.APP_TOOL_NOT_ALLOWED);
    }

    @Test
    void aTrustedAppMayChangeThingsForSomeoneWhoMayEditTheBoard() {
        register("outage-ops", "OutageOpsApp", "trusted", "[\"report_outage\"]");
        String app = "/gadgetInstance/" + place("OutageOpsApp") + "/app";
        assertThat(body(alice.get().uri(app).exchange()).get("allowedMethods").toString()).contains("ui/open-link");
        JsonNode reported = body(alice.post().uri(app + "/tool").contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\":\"report_outage\",\"arguments\":{\"area\":\"Depot\"}}").exchange());
        assertThat(reported.at("/structuredContent/outage/area").asString()).isEqualTo("Depot");
    }

    private RestTestClient.ResponseSpec callTool(String app, String tool) {
        return alice.post().uri(app + "/tool").contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\":\"" + tool + "\"}").exchange();
    }

    private void register(String id, String type, String trust, String include) {
        erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON).body("""
                {"@type":"CapabilityManifest","id":"%s","publisher":"tests","version":"1.0.0","displayName":"%s",
                 "engines":{"armature":"^1.1.0"},"trust":"%s",
                 "contributes":{"mcpServers":[{"id":"outages","url":"%s"}],
                   "tools":[{"server":"outages","include":%s}],
                   "gadgets":[{"@type":"%s","title":"Outages","description":"The outage map.",
                     "app":{"server":"outages","tool":"show_outage_map","origins":["https://tiles.example.org"]}}]}}"""
                .formatted(id, id, trust, OutageMapServer.PATH, include, type)).exchange().expectStatus().isCreated();
        registered.add(id);
    }

    private String place(String type) {
        JsonNode source = body(alice.get().uri("/gadgetType/" + type).exchange()).get("dataSource");
        JsonNode board = body(alice.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Outages\",\"rows\":[{\"structure\":\"one_col\"}]}").exchange());
        ObjectNode gadget = JSON.createObjectNode();
        gadget.put("@type", "McpAppGadget");
        gadget.put("title", "Outage map");
        gadget.set("board", JSON.createObjectNode().put("id", board.get("id").asString()));
        gadget.set("row", JSON.createObjectNode().put("id", board.at("/rows/0/id").asString()));
        gadget.put("column", 0);
        gadget.set("properties", JSON.createObjectNode().set("dataSource", source));
        return body(alice.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .header("If-Match", "\"1\"").body(gadget.toString()).exchange()).get("id").asString();
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return response.expectStatus().is2xxSuccessful().expectBody(JsonNode.class).returnResult().getResponseBody();
    }
}
