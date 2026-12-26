package com.addf.backend.armature.demo;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ProducesProblem;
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
 * The plan's INC-07 outcome for registering (SPEC-INC-07, 07a): the demo's third party MCP server, written with the
 * MCP SDK alone, becomes a capability from a two line manifest, with its name, version, tools, and app read from the
 * server; a server that does not answer is refused and nothing is stored. A real port, because Armature reaches the
 * server over HTTP as it would reach anyone's.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class OutageMapCapabilityTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;

    private RestTestClient erin;

    @BeforeEach
    void signIn() {
        erin = new SignedInClients(context).as(SignedInClients.ERIN);
    }

    @Test
    void twoLinesBecomeACapabilityReadFromTheServer() {
        JsonNode capability = get("/capability/outage-map");
        assertThat(capability.get("publisher").asString()).isEqualTo("outage-map");
        assertThat(capability.get("version").asString()).isEqualTo("1.0.0");
        assertThat(capability.get("displayName").asString()).isEqualTo("Outage map");
        assertThat(capability.get("description").asString()).isEqualTo("Open network outages by area, on a map.");
        assertThat(capability.get("trust").asString()).isEqualTo("untrusted");
        assertThat(capability.at("/contributes/mcpServers").asInt()).isEqualTo(1);
        assertThat(capability.at("/contributes/gadgets").asInt()).isEqualTo(1);

        JsonNode contributes = capability.at("/manifest/contributes");
        assertThat(contributes.at("/mcpServers/0/url").asString()).isEqualTo(OutageMapServer.PATH);
        assertThat(contributes.at("/tools/0/server").asString()).isEqualTo("outage-map");
        JsonNode gadget = contributes.at("/gadgets/0");
        assertThat(gadget.get("@type").asString()).isEqualTo("ShowOutageMapApp");
        assertThat(gadget.get("title").asString()).isEqualTo("Outage map");
        assertThat(gadget.at("/app/tool").asString()).isEqualTo("show_outage_map");
        assertThat(gadget.has("@baseType")).isFalse();
    }

    @Test
    void activatingProvesTheServerAnswers() {
        // Other tests in this context may have used, and so activated, the capability already: tests run in any order.
        if (!"ACTIVE".equals(get("/capability/outage-map").get("state").asString())) {
            JsonNode activated = erin.post().uri("/capability/outage-map/activate").exchange().expectStatus().isOk()
                    .expectBody(JsonNode.class).returnResult().getResponseBody();
            assertThat(activated.get("state").asString()).isEqualTo("ACTIVE");
        }
        assertThat(get("/capability/outage-map").get("state").asString()).isEqualTo("ACTIVE");
    }

    @Test
    @ProducesProblem("mcp-server-unavailable")
    void aServerThatDoesNotAnswerIsRefusedAndNothingIsStored() {
        expectProblem(erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON)
                .body("{\"id\":\"nowhere\",\"mcpServer\":\"/demo/mcp/nowhere\"}").exchange(),
                ProblemType.MCP_SERVER_UNAVAILABLE);
        erin.get().uri("/capability/nowhere").exchange().expectStatus().isNotFound();
    }

    @Test
    void aShortManifestIsCheckedBeforeAndAfterItsServerIsRead() {
        expectProblem(erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON)
                .body("{\"id\":\"maps\",\"mcpServer\":\"https://maps.example.org/mcp\",\"version\":\"2.0.0\"}")
                .exchange(), ProblemType.CAPABILITY_MANIFEST_INVALID);

        // The same server twice: its app's gadget type is already contributed, so the expanded manifest is refused.
        byte[] refused = erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON)
                .body("{\"id\":\"outage-copy\",\"mcpServer\":\"" + OutageMapServer.PATH + "\"}").exchange()
                .expectStatus().isEqualTo(422).expectBody().returnResult().getResponseBody();
        JsonNode problem = JSON.readTree(refused);
        assertThat(problem.at("/errors/0/pointer").asString()).isEqualTo("/contributes/gadgets/0/@type");
        erin.get().uri("/capability/outage-copy").exchange().expectStatus().isNotFound();
    }

    @Test
    void aServerOutsideTheAllowListIsAFieldProblem() {
        byte[] refused = erin.post().uri("/capability").contentType(MediaType.APPLICATION_JSON)
                .body("{\"id\":\"maps\",\"mcpServer\":\"https://maps.example.org/mcp\"}").exchange()
                .expectStatus().isEqualTo(422).expectBody().returnResult().getResponseBody();
        assertThat(JSON.readTree(refused).at("/errors/0/pointer").asString()).isEqualTo("/mcpServer");
    }

    private JsonNode get(String uri) {
        return erin.get().uri(uri).exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult()
                .getResponseBody();
    }
}
