package com.addf.backend.armature.a2a;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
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
 * Armature as an A2A agent (SPEC-INC-08, 08a): its card, and the three skills over JSON-RPC, each answered with a task
 * whose artifacts a peer can use. A real port, because answering with a gadget reads the demo services over HTTP.
 * Every call is a peer acting for a person (08b), with a token as the issuer writes one after a token exchange;
 * {@code A2aPeerAgentTest} goes through the exchange itself.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class A2aAgentTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    static final String PEER = "armature-peer-demo";
    static final String[] ALL_SCOPES = { "agent:compose", "board:read", "board:edit", "answer:pin" };

    @Autowired
    private WebApplicationContext context;

    private SignedInClients signedIn;

    @BeforeEach
    void clients() {
        signedIn = new SignedInClients(context);
    }

    @Test
    void theAgentCardIsOpenAndListsTheThreeSkills() throws Exception {
        MockHttpServletResponse response = signedIn.mvc().perform(get("/.well-known/agent-card.json")).andReturn()
                .getResponse();

        assertThat(response.getStatus()).isEqualTo(200);
        JsonNode card = JSON.readTree(response.getContentAsString());
        assertThat(card.get("name").asString()).isEqualTo("Armature");
        assertThat(card.get("url").asString()).endsWith("/a2a");
        assertThat(card.get("preferredTransport").asString()).isEqualTo("JSONRPC");
        assertThat(card.at("/capabilities/streaming").asBoolean()).isFalse();
        assertThat(card.get("skills").valueStream().map(skill -> skill.get("id").asString()).toList())
                .containsExactlyInAnyOrder("answer-with-gadget", "compose-board", "summarize-board");
    }

    @Test
    void theEndpointNeedsAToken() throws Exception {
        MockHttpServletResponse response = signedIn.mvc().perform(post("/a2a").contentType(MediaType.APPLICATION_JSON)
                .content(send(Map.of("skill", "summarize-board", "boardId", "x")))).andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).startsWith("application/problem+json");
    }

    @Test
    void composeBoardProposesABillingBoardWithTheLinksToApplyIt() throws Exception {
        JsonNode task = result(call(SignedInClients.BOB, send(billingBoard(false))));

        assertThat(task.at("/status/state").asString()).isEqualTo("completed");
        JsonNode board = artifact(task, "board");
        assertThat(board.get("@type").asString()).isEqualTo("BoardProposal");
        assertThat(board.get("title").asString()).isEqualTo("Billing for Acme");
        assertThat(board.at("/rows/0/gadgets").valueStream().map(gadget -> gadget.get("title").asString()).toList())
                .containsExactly("Charges by service", "Notes");
        JsonNode composition = artifact(task, "composition");
        assertThat(composition.get("state").asString()).isEqualTo("PROPOSED");
        assertThat(composition.get("newBoard").asBoolean()).isTrue();
        assertThat(composition.at("/links/arm:apply").asString()).startsWith("http").endsWith("/apply");
        assertThat(text(task, "summary")).contains("Nothing changes until the person applies it");
    }

    @Test
    void composeBoardWithApplyHandsBackTheBoardAsItIsNow() throws Exception {
        JsonNode task = result(call(SignedInClients.BOB, send(billingBoard(true))));

        assertThat(task.at("/status/state").asString()).isEqualTo("completed");
        JsonNode board = artifact(task, "board");
        assertThat(board.get("@type").asString()).isEqualTo("Board");
        assertThat(board.get("href").asString()).startsWith("http").contains("/board/");
        assertThat(board.at("/links/self").asString()).isEqualTo(board.get("href").asString());
        assertThat(board.get("gadgetInstance").valueStream().map(gadget -> gadget.get("@type").asString()).toList())
                .containsExactly("BarChartComponent", "TextComponent");
        assertThat(artifact(task, "composition").get("state").asString()).isEqualTo("APPLIED");

        String boardId = board.get("id").asString();
        signedIn.as(SignedInClients.BOB).get().uri("/board/{id}", boardId).exchange().expectStatus().isOk();
        signedIn.as(SignedInClients.CAROL).get().uri("/board/{id}", boardId).exchange().expectStatus().isNotFound();
    }

    @Test
    void summarizeBoardDescribesTheBoardInWordsAndJson() throws Exception {
        String boardId = artifact(result(call(SignedInClients.BOB, send(billingBoard(true)))), "board").get("id")
                .asString();

        JsonNode task = result(call(SignedInClients.BOB, send(Map.of("skill", "summarize-board", "boardId", boardId))));

        assertThat(task.at("/status/state").asString()).isEqualTo("completed");
        assertThat(text(task, "summary")).startsWith("The board \"Billing for Acme\" is draft.")
                .contains("\"Charges by service\" (BarChartComponent)");
        assertThat(artifact(task, "board").get("id").asString()).isEqualTo(boardId);
    }

    @Test
    void answerWithGadgetHandsBackTheGadgetAndTheValueReadNow() throws Exception {
        JsonNode task = result(call(SignedInClients.BOB, send(Map.of("skill", "answer-with-gadget",
                "question", "What am I paying for?", "view", "billing-charges"))));

        assertThat(task.at("/status/state").asString()).isEqualTo("completed");
        JsonNode gadget = artifact(task, "gadget");
        assertThat(gadget.get("@type").asString()).isEqualTo("BarChartComponent");
        assertThat(gadget.at("/properties/dataSource/endpoint/id").asString()).isEqualTo("demo-billing");
        assertThat(gadget.get("value").isArray()).isTrue();
        assertThat(gadget.at("/links/arm:pin").asString()).startsWith("http").endsWith("/pin");
    }

    @Test
    void aRefusalFailsTheTaskWithTheProblemsHelpPage() throws Exception {
        JsonNode task = result(call(SignedInClients.BOB, send(Map.of("skill", "summarize-board",
                "boardId", UUID.randomUUID().toString()))));

        assertThat(task.at("/status/state").asString()).isEqualTo("failed");
        assertThat(task.at("/status/message/metadata/problem").asString()).isEqualTo("resource-not-found");
        assertThat(task.at("/status/message/metadata/help").asString()).endsWith("/help/problems/resource-not-found");
    }

    @Test
    void aRequestWithoutASkillOrWithAWrongOneFailsSayingWhichSkillsThereAre() throws Exception {
        JsonNode none = result(call(SignedInClients.BOB, send(Map.of("title", "x"))));
        JsonNode wrong = result(call(SignedInClients.BOB, send(Map.of("skill", "book-flight"))));
        JsonNode incomplete = result(call(SignedInClients.BOB, send(Map.of("skill", "compose-board", "title", "x"))));

        assertThat(none.at("/status/state").asString()).isEqualTo("failed");
        assertThat(none.at("/status/message/parts/0/text").asString()).contains("compose-board");
        assertThat(wrong.at("/status/message/parts/0/text").asString()).contains("no skill 'book-flight'");
        assertThat(incomplete.at("/status/message/parts/0/text").asString()).contains("needs 'rows'");
    }

    @Test
    void aTaskIsOnlyTheCallersOwn() throws Exception {
        JsonNode task = result(call(SignedInClients.BOB, send(billingBoard(false))));
        String getTask = JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 2, "method", "tasks/get",
                "params", Map.of("id", task.get("id").asString())));

        assertThat(result(call(SignedInClients.BOB, getTask)).get("id").asString()).isEqualTo(task.get("id").asString());
        JsonNode refused = JSON.readTree(call(SignedInClients.ALICE, getTask));
        assertThat(refused.at("/error/code").asInt()).isEqualTo(-32001);
    }

    @Test
    void protocolFaultsAreJsonRpcErrors() throws Exception {
        assertThat(JSON.readTree(call(SignedInClients.BOB, "{not json")).at("/error/code").asInt()).isEqualTo(-32700);
        assertThat(JSON.readTree(call(SignedInClients.BOB, JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 1,
                "method", "message/stream", "params", Map.of())))).at("/error/code").asInt()).isEqualTo(-32601);
        assertThat(JSON.readTree(call(SignedInClients.BOB, JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 1,
                "method", "tasks/get")))).at("/error/code").asInt()).isEqualTo(-32602);
    }

    private static Map<String, Object> billingBoard(boolean apply) {
        return Map.of("skill", "compose-board", "title", "Billing for Acme", "apply", apply,
                "rows", List.of(Map.of("layout", "two_col_equal", "gadgets", List.of(
                        Map.of("type", "BarChartComponent", "title", "Charges by service", "column", 0),
                        Map.of("type", "TextComponent", "title", "Notes", "column", 1)))));
    }

    /** A {@code message/send} request with {@code data} as its only part. */
    static String send(Map<String, Object> data) {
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

    private static JsonNode artifact(JsonNode task, String name) {
        return parts(task, name, "data").getFirst().get("data");
    }

    private static String text(JsonNode task, String name) {
        return parts(task, name, "text").getFirst().get("text").asString();
    }

    private static List<JsonNode> parts(JsonNode task, String name, String kind) {
        List<JsonNode> found = new ArrayList<>();
        task.get("artifacts").valueStream().filter(artifact -> artifact.get("name").asString().equals(name))
                .forEach(artifact -> artifact.get("parts").valueStream()
                        .filter(part -> part.get("kind").asString().equals(kind)).forEach(found::add));
        assertThat(found).as("%s part of artifact %s in %s", kind, name, task).isNotEmpty();
        return found;
    }
}
