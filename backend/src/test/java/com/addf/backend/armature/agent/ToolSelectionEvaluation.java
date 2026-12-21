package com.addf.backend.armature.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardDetails;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.ExpectedVersion;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.board.RowLayout;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.SignedInClients;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Measures how often the assistant's model picks the right tools, on a fixed prompt set (SPEC-INC-03,
 * scope 9; plan guardrail 8, "measured claims only"). It sends each prompt in
 * {@code agent/tool-selection/prompts.json} three times through {@link AgentService}, signed in as Alice
 * with the fixture's board made for real (INC-03b),
 * records every tool the model asks to call (including calls the one change per message cap turns away),
 * and writes the accuracy, the extra calls, and every miss to {@code target/tool-selection/}.
 *
 * <p>A run counts as right when the set of tools the model called is one of the sets the prompt lists for
 * the tool set in use (decision 10). The tool set is found from the registered tools: {@code compose_board}
 * means the INC-03 tools ({@code inc03}), otherwise the intent tools ({@code intent}).
 *
 * <p>Needs a model that answers, so it is tagged {@code tool-eval} and left out of every default and CI
 * run; it skips when the configured model is not reachable. See {@code docs/agent/tool-selection.md}:
 * {@code ./mvnw test -Dgroups=tool-eval -DexcludedGroups= -Dtest=ToolSelectionEvaluation}.
 */
@Tag("tool-eval")
@SpringBootTest(classes = { com.addf.backend.armature.ArmatureApplication.class, ToolSelectionEvaluation.Recording.class })
class ToolSelectionEvaluation {

    private static final int RUNS = Integer.getInteger("toolEval.runs", 3);
    private static final Path OUTPUT = Path.of("target/tool-selection");
    private static final Path LIBRARY = Path.of("../web/hosts/react/public/assets/api/library.json");
    private static final List<String> CALLS = Collections.synchronizedList(new ArrayList<>());

    @Autowired
    private AgentService agent;

    @Autowired
    private BoardService boards;

    @Autowired
    private ActorResolver actors;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private Environment environment;

    @Autowired
    private List<ToolCallbackProvider> toolProviders;

    private final JsonMapper json = JsonMapper.builder().build();

    /** Before the application starts, which would fail trying to reach a model that is not there. */
    @BeforeAll
    static void aModelAnswers() {
        Assumptions.assumeTrue(modelAnswers(), "No model to ask: start Ollama, or set AGENT_CHAT_MODEL=anthropic "
                + "and ANTHROPIC_API_KEY");
    }

    @Test
    void measureToolSelection() throws Exception {
        JsonNode prompts = json.readTree(getClass().getResourceAsStream("/agent/tool-selection/prompts.json"));
        JsonNode library = json.readTree(Files.readString(LIBRARY));
        Actor alice = actors.resolve(new SignedInClients(context).userId(SignedInClients.ALICE), Map.of()).orElseThrow();
        ObjectNode fixture = (ObjectNode) prompts.get("request");
        ((ObjectNode) fixture.get("boardContext")).put("boardHref", "/board/" + salesBoard(alice, fixture).id());
        String toolSet = toolNames().contains("compose_board") ? "inc03" : "intent";

        List<Map<String, Object>> results = new ArrayList<>();
        int right = 0;
        int achievableRight = 0;
        int achievableRuns = 0;
        int extraCalls = 0;
        for (JsonNode prompt : prompts.get("prompts")) {
            JsonNode expected = prompt.at("/expected/" + toolSet);
            for (int run = 0; run < RUNS; run++) {
                List<String> called = ask(alice, fixture, library, prompt.get("message").asString());
                Set<String> distinct = new TreeSet<>(called);
                boolean correct = !expected.isNull() && acceptable(expected).contains(distinct);
                right += correct ? 1 : 0;
                if (!expected.isNull()) {
                    achievableRuns++;
                    achievableRight += correct ? 1 : 0;
                }
                extraCalls += called.size() - distinct.size();
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("prompt", prompt.get("id").asString());
                result.put("run", run + 1);
                result.put("called", called);
                result.put("correct", correct);
                results.add(result);
            }
        }
        int runs = results.size();
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("toolSet", toolSet);
        summary.put("toolCount", toolNames().size());
        summary.put("model", model());
        summary.put("when", Instant.now().toString());
        summary.put("runsPerPrompt", RUNS);
        summary.put("accuracy", ratio(right, runs));
        summary.put("accuracyOnAchievable", ratio(achievableRight, achievableRuns));
        summary.put("repeatedCalls", extraCalls);
        summary.put("results", results);
        write(toolSet, summary, results);
        assertThat(runs).isEqualTo(prompts.get("prompts").size() * RUNS);
    }

    /**
     * One chat turn as the signed in Alice, straight through {@link AgentService}; the tools the model asked
     * for, in order, from {@link Recording}.
     */
    private List<String> ask(Actor alice, JsonNode fixture, JsonNode library, String message) throws InterruptedException {
        ObjectNode body = ((ObjectNode) fixture.deepCopy()).put("message", message);
        body.set("gadgetLibrary", library);
        CALLS.clear();
        CountDownLatch done = new CountDownLatch(1);
        SseEmitter emitter = new SseEmitter(0L) {
            @Override
            public synchronized void complete() {
                done.countDown();
            }

            @Override
            public synchronized void completeWithError(Throwable failure) {
                done.countDown();
            }
        };
        agent.chatStream(json.treeToValue(body, AgentRequest.class), alice, emitter);
        done.await(3, TimeUnit.MINUTES);
        synchronized (CALLS) {
            return List.copyOf(CALLS);
        }
    }

    /** The fixture's board, made for Alice with its gadgets, so reading and reshaping it works for real. */
    private Board salesBoard(Actor alice, JsonNode fixture) {
        Board board = boards.create(alice, new BoardDetails(fixture.at("/boardContext/boardTitle").asString(), null,
                null, null), List.of(RowLayout.TWO_COL_EQUAL, RowLayout.ONE_COL));
        int index = 0;
        for (JsonNode gadget : fixture.get("boardGadgets")) {
            String row = board.rows().get(index < 2 ? 0 : 1).id();
            board = boards.addGadgetInstance(alice, board.id(), new GadgetInstance(null, gadget.get("componentType").asString(),
                    gadget.get("title").asString(), row, index < 2 ? index : 0, index, Map.of()), ExpectedVersion.any())
                    .value().board();
            index++;
        }
        return board;
    }

    private static Set<Set<String>> acceptable(JsonNode expected) {
        Set<Set<String>> sets = new LinkedHashSet<>();
        for (JsonNode option : expected) {
            Set<String> tools = new TreeSet<>();
            option.forEach(tool -> tools.add(tool.asString()));
            sets.add(tools);
        }
        return sets;
    }

    private Set<String> toolNames() {
        Set<String> names = new TreeSet<>();
        for (ToolCallbackProvider provider : toolProviders) {
            for (ToolCallback callback : provider.getToolCallbacks()) {
                names.add(callback.getToolDefinition().name());
            }
        }
        return names;
    }

    private String model() {
        String provider = environment.getProperty("spring.ai.model.chat", "ollama");
        return provider + ":" + environment.getProperty("spring.ai." + provider + ".chat.model",
                environment.getProperty("spring.ai." + provider + ".chat.options.model", "default"));
    }

    /** The same choice application.properties makes: AGENT_CHAT_MODEL, Ollama unless it says anthropic. */
    private static boolean modelAnswers() {
        if ("anthropic".equals(System.getenv("AGENT_CHAT_MODEL"))) {
            String key = System.getenv("ANTHROPIC_API_KEY");
            return key != null && !key.isBlank();
        }
        try {
            String base = System.getenv().getOrDefault("SPRING_AI_OLLAMA_BASE_URL", "http://localhost:11434");
            return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(base + "/api/tags"))
                    .timeout(Duration.ofSeconds(2)).build(), HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
        } catch (IOException | InterruptedException unreachable) {
            return false;
        }
    }

    private void write(String toolSet, Map<String, Object> summary, List<Map<String, Object>> results) throws IOException {
        Files.createDirectories(OUTPUT);
        Files.writeString(OUTPUT.resolve(toolSet + ".json"), json.writerWithDefaultPrettyPrinter().writeValueAsString(summary));
        StringBuilder markdown = new StringBuilder("| Tool set | Tools | Model | Accuracy | On achievable prompts | Repeated calls |\n"
                + "| --- | --- | --- | --- | --- | --- |\n");
        markdown.append("| %s | %s | %s | %s | %s | %s |%n%nMisses:%n%n".formatted(toolSet, summary.get("toolCount"),
                summary.get("model"), summary.get("accuracy"), summary.get("accuracyOnAchievable"),
                summary.get("repeatedCalls")));
        results.stream().filter(result -> !(Boolean) result.get("correct")).forEach(result -> markdown.append(
                "- %s (run %s): called %s%n".formatted(result.get("prompt"), result.get("run"), result.get("called"))));
        Files.writeString(OUTPUT.resolve(toolSet + ".md"), markdown);
        System.out.println(markdown);
    }

    private static String ratio(int part, int whole) {
        return whole == 0 ? "n/a" : "%d/%d (%.0f%%)".formatted(part, whole, 100.0 * part / whole);
    }

    /**
     * Wraps the application's tool calling so every tool call the model asks for is recorded by name
     * before it runs, whatever the tools themselves then do.
     */
    @TestConfiguration
    static class Recording {

        @Bean
        @Primary
        ToolCallingManager recordingToolCallingManager() {
            ToolCallingManager delegate = ToolCallingManager.builder().build();
            return new ToolCallingManager() {
                @Override
                public List<org.springframework.ai.tool.definition.ToolDefinition> resolveToolDefinitions(
                        org.springframework.ai.model.tool.ToolCallingChatOptions options) {
                    return delegate.resolveToolDefinitions(options);
                }

                @Override
                public ToolExecutionResult executeToolCalls(Prompt prompt, ChatResponse response) {
                    response.getResults().forEach(generation -> generation.getOutput().getToolCalls()
                            .forEach(call -> CALLS.add(call.name())));
                    return delegate.executeToolCalls(prompt, response);
                }
            };
        }
    }
}
