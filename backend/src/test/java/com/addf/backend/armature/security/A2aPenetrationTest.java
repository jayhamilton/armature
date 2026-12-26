package com.addf.backend.armature.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.addf.backend.armature.identity.SignedInClients;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The penetration test of the A2A agent (SPEC-INC-10, 10c): what {@code A2aAgentTest} and {@code A2aPeerAgentTest}
 * do not already try. A peer acting for one organization's person reaching another organization's board, and one
 * person's peer cancelling another person's task.
 */
@SpringBootTest(properties = "spring.ai.ollama.init.pull-model-strategy=never")
class A2aPenetrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PEER = "armature-peer-demo";
    private static final List<Map<String, Object>> ROWS = List.of(Map.of("layout", "one_col", "gadgets",
            List.of(Map.of("type", "TextComponent", "title", "Notes", "column", 0))));
    private static final String[] ALL_SCOPES = { "agent:compose", "board:read", "board:edit", "answer:pin" };

    @Autowired
    private WebApplicationContext context;

    private SignedInClients signedIn;

    @BeforeEach
    void clients() {
        signedIn = new SignedInClients(context);
    }

    @Test
    void aPeerActingForCarolCannotReachDefaultsBoard() throws Exception {
        JsonNode task = result(call(SignedInClients.ALICE, send(Map.of("skill", "compose-board", "title", "Acme A2A",
                "apply", true, "rows", ROWS))));
        String boardId = task.get("artifacts").valueStream()
                .filter(artifact -> artifact.get("name").asString().equals("board")).findFirst().orElseThrow()
                .at("/parts/0/data/id").asString();

        for (Map<String, Object> asked : List.<Map<String, Object>>of(
                Map.of("skill", "summarize-board", "boardId", boardId),
                Map.of("skill", "compose-board", "boardId", boardId, "title", "Taken", "apply", true, "rows", ROWS))) {
            JsonNode refused = result(call(SignedInClients.CAROL, send(asked)));
            assertThat(refused.at("/status/state").asString()).isEqualTo("failed");
            assertThat(refused.at("/status/message/metadata/problem").asString()).isEqualTo("resource-not-found");
            assertThat(refused.toString()).doesNotContain("Acme A2A");
        }
    }

    @Test
    void onePersonsPeerCannotCancelAnothersTask() throws Exception {
        JsonNode task = result(call(SignedInClients.BOB, send(Map.of("skill", "compose-board", "title", "Bob's",
                "rows", ROWS))));
        String cancel = JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 3, "method", "tasks/cancel",
                "params", Map.of("id", task.get("id").asString())));
        JsonNode refused = JSON.readTree(call(SignedInClients.ALICE, cancel));
        assertThat(refused.has("error")).as(refused.toString()).isTrue();
    }

    private static String send(Map<String, Object> data) {
        return JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 1, "method", "message/send",
                "params", Map.of("message", Map.of("role", "user", "kind", "message",
                        "messageId", UUID.randomUUID().toString(),
                        "parts", List.of(Map.of("kind", "data", "data", data))))));
    }

    private String call(String email, String body) throws Exception {
        MockHttpServletResponse response = signedIn.mvc().perform(post("/a2a")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + signedIn.delegatedToken(email, PEER, ALL_SCOPES))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        return response.getContentAsString();
    }

    private static JsonNode result(String response) {
        JsonNode answer = JSON.readTree(response);
        assertThat(answer.has("result")).as(response).isTrue();
        return answer.get("result");
    }
}
