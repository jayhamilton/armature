package com.addf.backend.armature.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.capability.CapabilityTools;
import com.addf.backend.armature.datasource.DataView;
import com.addf.backend.armature.datasource.DataViewCatalog;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.SignedInClients;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * MCP tools at work (SPEC-INC-07, 07b): a data view over the Status map server's {@code list_incidents} reads the demo's
 * incidents through {@code McpToolSource}; the assistant is offered a capability's read only tools by their prefixed
 * names, never a tool its filter leaves out, and tools that change things only when the capability is trusted; and
 * {@code GET /capability/{id}/tool} says which tools are offered and why the others are not.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class McpToolsTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Actor ALICE = new Actor("alice", "acme", "Alice", Set.of());

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DataViewCatalog views;

    @Autowired
    private CapabilityTools tools;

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
    void aDataViewReadsAnMcpTool() {
        register("""
                {"@type":"CapabilityManifest","id":"incident-report","publisher":"tests","version":"1.0.0",
                 "displayName":"Incident report","engines":{"armature":"^1.1.0"},
                 "contributes":{"mcpServers":[{"id":"incidents","url":"%s"}],
                   "dataSources":[{"id":"open-incidents","title":"Open incidents","description":"the open incidents",
                     "gadgetType":"TableComponent","source":{"@type":"McpToolSource","server":"incidents",
                     "tool":"list_incidents","select":"/incidents","updateMode":"none"}}]}}""".formatted(StatusMapServer.PATH));
        DataView view = views.view("open-incidents").orElseThrow();
        String gadget = placeGadget(JSON.valueToTree(view.dataSource()));

        // Incidents reported by another test may be there too; the slowdown follows the scenario.
        assertThat(areas(data(gadget))).doesNotContain("East");
        scenario.move(DemoStep.SLOWDOWN);
        JsonNode incidents = data(gadget).get("value");
        assertThat(areas(data(gadget))).contains("East");
        assertThat(incidents.findValuesAsString("cause")).contains("More visitors than the servers can serve");
    }

    @Test
    void theAssistantIsOfferedReadOnlyIncludedToolsByTheirPrefixedNames() {
        // Status map (two lines, untrusted): every tool through its filter, but not the one that changes things.
        assertThat(names(tools.tools(ALICE))).contains("status_map_list_incidents", "status_map_show_status_map")
                .doesNotContain("status_map_report_incident");
        assertThat(tools.tools(null)).isEmpty();

        register("""
                {"@type":"CapabilityManifest","id":"incident-desk","publisher":"tests","version":"1.0.0",
                 "displayName":"Incident desk","engines":{"armature":"^1.1.0"},"trust":"trusted",
                 "contributes":{"mcpServers":[{"id":"incidents","url":"%s"}],
                   "tools":[{"server":"incidents","prefix":"desk","exclude":["show_status_map"]}]}}"""
                .formatted(StatusMapServer.PATH));
        List<ToolCallback> offered = tools.tools(ALICE);
        assertThat(names(offered)).contains("desk_list_incidents", "desk_report_incident").doesNotContain("desk_show_status_map");

        ToolCallback report = offered.stream().filter(tool -> tool.getToolDefinition().name().equals("desk_report_incident"))
                .findFirst().orElseThrow();
        assertThat(report.getToolDefinition().inputSchema()).contains("\"area\"");
        assertThat(report.call("{\"area\":\"Harbor\",\"cause\":\"A test\"}")).contains("Harbor");
        ToolCallback list = offered.stream().filter(tool -> tool.getToolDefinition().name().equals("desk_list_incidents"))
                .findFirst().orElseThrow();
        assertThat(list.call("{}")).contains("Harbor");
    }

    @Test
    void theToolListSaysWhatIsOfferedAndWhyNot() {
        JsonNode listed = erin.get().uri("/capability/status-map/tool").exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        Map<String, JsonNode> byName = new java.util.HashMap<>();
        listed.forEach(tool -> byName.put(tool.get("name").asString(), tool));
        assertThat(byName).containsOnlyKeys("list_incidents", "show_status_map", "report_incident");
        assertThat(byName.get("list_incidents").get("id").asString()).isEqualTo("status_map_list_incidents");
        assertThat(byName.get("list_incidents").get("offered").asBoolean()).isTrue();
        assertThat(byName.get("show_status_map").get("app").asString()).isEqualTo(StatusMapServer.MAP_RESOURCE);
        JsonNode report = byName.get("report_incident");
        assertThat(report.get("readOnly").asBoolean()).isFalse();
        assertThat(report.get("offered").asBoolean()).isFalse();
        assertThat(report.get("why").asString()).contains("trusted");

        erin.get().uri("/capability/status-map/tool/status_map_list_incidents").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.href").isEqualTo("/capability/status-map/tool/status_map_list_incidents");
        erin.get().uri("/capability/hosting/tool").exchange().expectStatus().isOk().expectBody().json("[]");
    }

    private void register(String manifest) {
        String id = JSON.readTree(manifest).get("id").asString();
        erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON).body(manifest).exchange()
                .expectStatus().isCreated();
        registered.add(id);
    }

    private String placeGadget(JsonNode dataSource) {
        JsonNode board = body(alice.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"Incidents\",\"rows\":[{\"structure\":\"one_col\"}]}").exchange());
        ObjectNode gadget = JSON.createObjectNode();
        gadget.put("@type", "TableComponent");
        gadget.put("title", "Open incidents");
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

    private static List<String> areas(JsonNode data) {
        return data.get("value").findValuesAsString("area");
    }

    private static List<String> names(List<ToolCallback> callbacks) {
        return callbacks.stream().map(tool -> tool.getToolDefinition().name()).toList();
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return response.expectStatus().is2xxSuccessful().expectBody(JsonNode.class).returnResult().getResponseBody();
    }
}
