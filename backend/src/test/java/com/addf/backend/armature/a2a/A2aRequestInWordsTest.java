package com.addf.backend.armature.a2a;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import com.addf.backend.armature.identity.SignedInClients;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A request in words (SPEC-INC-08, 08c): a text part with no skill input runs the assistant as the person, through
 * the real chat client, tools, and tool context, and what it proposes becomes the same artifacts {@code compose-board}
 * hands back. The model is scripted, so the test needs no Ollama (the owner asked on 2026-12-21 for none): it calls
 * {@code compose_board} once, and then replies.
 */
@SpringBootTest(properties = "spring.ai.ollama.init.pull-model-strategy=never")
class A2aRequestInWordsTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ScriptedChatModel model;

    private SignedInClients signedIn;

    @BeforeEach
    void clients() {
        signedIn = new SignedInClients(context);
        model.prompts.clear();
        model.toolAnswers.clear();
    }

    @Test
    void aRequestInWordsIsComposedByTheAssistantAndHandedBackAsArtifacts() throws Exception {
        JsonNode task = result(call(signedIn.delegatedToken(SignedInClients.BOB, A2aAgentTest.PEER,
                A2aAgentTest.ALL_SCOPES), words("A billing board for my customer Acme Corp, please", null)));

        assertThat(task.at("/status/state").asString()).isEqualTo("completed");
        JsonNode board = artifact(task, "board");
        assertThat(board.get("@type").asString()).isEqualTo("BoardProposal");
        assertThat(board.get("title").asString()).isEqualTo("Billing for Acme Corp");
        assertThat(artifact(task, "composition").at("/links/arm:apply").asString()).endsWith("/apply");
        assertThat(text(task)).isEqualTo("I proposed a billing board for Acme Corp; apply it to keep it.");

        String system = model.prompts.getFirst().getInstructions().stream().filter(SystemMessage.class::isInstance)
                .map(Message::getText).findFirst().orElseThrow();
        assertThat(system).contains("another organization's agent").contains("compose_board");
    }

    @Test
    void theSkillTheMessageNamesIsThePeersGoalInThePrompt() throws Exception {
        result(call(signedIn.delegatedToken(SignedInClients.BOB, A2aAgentTest.PEER, A2aAgentTest.ALL_SCOPES),
                words("Something for my customer's bill", "compose-board")));

        assertThat(model.prompts.getFirst().getInstructions().stream().map(Message::getText).toList())
                .anySatisfy(text -> assertThat(text).contains("asked for the 'compose-board' skill"));
    }

    @Test
    void thePeersGrantHoldsForRequestsInWordsToo() throws Exception {
        JsonNode task = result(call(signedIn.delegatedToken(SignedInClients.BOB, A2aAgentTest.PEER, "board:read"),
                words("A billing board for my customer Acme Corp, please", null)));

        // The tool was refused, so nothing was proposed; the assistant's reply is still the summary.
        assertThat(task.at("/status/state").asString()).isEqualTo("completed");
        assertThat(task.get("artifacts").valueStream().map(artifact -> artifact.get("name").asString()).toList())
                .containsExactly("summary");
        String toolAnswer = model.toolAnswers.getLast();
        assertThat(toolAnswer).contains("not granted 'agent:compose'");
    }

    private static String words(String text, String skill) {
        Map<String, Object> message = new java.util.LinkedHashMap<>(Map.of("role", "user", "kind", "message",
                "messageId", UUID.randomUUID().toString(), "parts", List.of(Map.of("kind", "text", "text", text))));
        if (skill != null) {
            message.put("metadata", Map.of("skill", skill));
        }
        return JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 1, "method", "message/send",
                "params", Map.of("message", message)));
    }

    private String call(String token, String body) throws Exception {
        MockHttpServletResponse response = signedIn.mvc().perform(post("/a2a")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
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
        return task.get("artifacts").valueStream().filter(artifact -> artifact.get("name").asString().equals(name))
                .findFirst().orElseThrow().at("/parts/0/data");
    }

    private static String text(JsonNode task) {
        return task.get("artifacts").valueStream().filter(artifact -> artifact.get("name").asString().equals("summary"))
                .findFirst().orElseThrow().at("/parts/0/text").asString();
    }

    @TestConfiguration
    static class Scripted {

        @Bean
        @Primary
        ScriptedChatModel scriptedChatModel() {
            return new ScriptedChatModel();
        }
    }

    /**
     * A model that answers every turn the same way: it calls {@code compose_board} with a billing board, lets Spring
     * AI's tool calling manager run the real tool with the turn's tool context, and then replies.
     */
    static class ScriptedChatModel implements ChatModel {

        final List<Prompt> prompts = new CopyOnWriteArrayList<>();
        final List<String> toolAnswers = new CopyOnWriteArrayList<>();
        private final ToolCallingManager tools = ToolCallingManager.builder().build();

        @Override
        public ChatResponse call(Prompt prompt) {
            prompts.add(prompt);
            String arguments = JSON.writeValueAsString(Map.of("title", "Billing for Acme Corp",
                    "rows", List.of(Map.of("layout", "two_col_equal", "gadgets", List.of(
                            Map.of("type", "BarChartComponent", "title", "Charges by service", "column", 0),
                            Map.of("type", "NumberCardComponent", "title", "Balance due", "column", 1))))));
            ChatResponse toolCall = new ChatResponse(List.of(new Generation(AssistantMessage.builder().content("")
                    .toolCalls(List.of(new AssistantMessage.ToolCall("call-1", "function", "compose_board", arguments)))
                    .build())));
            ToolExecutionResult executed = tools.executeToolCalls(prompt, toolCall);
            List<Message> history = new ArrayList<>(executed.conversationHistory());
            history.stream().filter(ToolResponseMessage.class::isInstance).map(ToolResponseMessage.class::cast)
                    .flatMap(message -> message.getResponses().stream())
                    .forEach(response -> toolAnswers.add(response.responseData()));
            return new ChatResponse(List.of(new Generation(
                    new AssistantMessage("I proposed a billing board for Acme Corp; apply it to keep it."))));
        }

        /** Tool calling options, so the chat client hands the turn's tools and tool context to {@link #call}. */
        @Override
        public ChatOptions getOptions() {
            return ToolCallingChatOptions.builder().build();
        }

        @Override
        public ChatOptions getDefaultOptions() {
            return getOptions();
        }
    }
}
