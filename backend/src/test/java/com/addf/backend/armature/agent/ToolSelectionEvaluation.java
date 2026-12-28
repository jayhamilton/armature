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
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardDetails;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.ExpectedVersion;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.board.RowLayout;
import com.addf.backend.armature.agent.agui.TextMessageContent;
import com.addf.backend.armature.identity.ActingAs;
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
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

import tools.jackson.core.JacksonException;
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
 * <p>{@link ToolSelectionScore} says when a run is right. The demo's online store is slow while it runs, and the web server is
 * real, so questions about the services read real answers (SPEC-INC-13, 13b).
 *
 * <p>Needs a model that answers, so it is tagged {@code tool-eval} and left out of every default and CI
 * run; it skips when the configured model is not reachable. See {@code docs/agent/tool-selection.md}:
 * {@code ./mvnw test -Dgroups=tool-eval -DexcludedGroups= -Dtest=ToolSelectionEvaluation}.
 */
@Tag("tool-eval")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = { com.addf.backend.armature.ArmatureApplication.class, ToolSelectionEvaluation.Recording.class })
class ToolSelectionEvaluation {

    private static final int RUNS = Integer.getInteger("toolEval.runs", 3);
    /** Only these groups or ids of prompts, comma separated, for a quick look; a recorded result has them all. */
    private static final List<String> ONLY = List.of(System.getProperty("toolEval.groups", "").split(","));
    /** Names the result files, so a measurement before a change and one after it can sit side by side. */
    private static final String LABEL = System.getProperty("toolEval.label", "current");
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

    /** Every prompt, {@code RUNS} times, scored by {@link ToolSelectionScore} and grouped by kind of request. */
    @Test
    void measureToolSelection() throws Exception {
        JsonNode prompts = prompts();
        JsonNode library = json.readTree(Files.readString(LIBRARY));
        SignedInClients signedIn = new SignedInClients(context);
        Actor alice = actors.resolve(signedIn.userId(SignedInClients.ALICE), Map.of()).orElseThrow();
        ObjectNode fixture = (ObjectNode) prompts.get("request");
        ((ObjectNode) fixture.get("boardContext")).put("boardHref", "/board/" + salesBoard(boards, alice, fixture).id());
        signedIn.as(SignedInClients.ALICE).post().uri("/demo/scenario/slowdown").exchange().expectStatus().isOk();
        String expectedKey = toolNames().contains("compose_board") ? "inc03" : "intent";

        List<Map<String, Object>> results = new ArrayList<>();
        Map<String, int[]> groups = new LinkedHashMap<>();
        int[] all = new int[4];
        int extraCalls = 0;
        for (JsonNode prompt : prompts.get("prompts")) {
            if (!ONLY.contains("") && !ONLY.contains(prompt.get("group").asString())
                    && !ONLY.contains(prompt.get("id").asString())) {
                continue;
            }
            for (int run = 0; run < RUNS; run++) {
                long started = System.nanoTime();
                Turn turn = ask(alice, fixture, library, prompt.get("message").asString());
                ToolSelectionScore score = ToolSelectionScore.of(prompt, expectedKey, turn.calls(), turn.reply());
                String group = prompt.get("group").asString();
                for (int[] tally : List.of(all, groups.computeIfAbsent(group, any -> new int[4]))) {
                    tally[0]++;
                    tally[1] += score.achievable() ? 1 : 0;
                    tally[2] += score.right() ? 1 : 0;
                    tally[3] += score.complete() ? 1 : 0;
                }
                extraCalls += turn.calls().size() - new TreeSet<>(turn.calls()).size();
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("prompt", prompt.get("id").asString());
                result.put("run", run + 1);
                result.put("called", turn.calls());
                result.put("correct", score.right());
                result.put("complete", score.complete());
                result.put("seconds", Duration.ofNanos(System.nanoTime() - started).toSeconds());
                result.put("ended", turn.ended());
                result.put("reply", turn.reply());
                results.add(result);
                System.out.printf("toolEval %s run %d: %s right=%s complete=%s %ss %s%n", result.get("prompt"), run + 1,
                        turn.calls(), score.right(), score.complete(), result.get("seconds"), turn.ended());
            }
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("label", LABEL);
        summary.put("toolCount", toolNames().size());
        summary.put("model", model());
        summary.put("when", Instant.now().toString());
        summary.put("runsPerPrompt", RUNS);
        summary.put("accuracy", ratio(all[2], all[0]));
        summary.put("accuracyOnAchievable", ratio(all[2], all[1]));
        summary.put("complete", ratio(all[3], all[1]));
        summary.put("repeatedCalls", extraCalls);
        summary.put("groups", groups);
        summary.put("results", results);
        write(summary, groups, results);
        assertThat(results).as("turns the model answered").anyMatch(result -> "finished".equals(result.get("ended")));
    }

    static JsonNode prompts() {
        return JsonMapper.builder().build().readTree(
                ToolSelectionEvaluation.class.getResourceAsStream("/agent/tool-selection/prompts.json"));
    }

    /** What one turn came to: its tool calls in order, its reply, and whether it finished, failed, or ran out of time. */
    private record Turn(List<String> calls, String reply, String ended) {
    }

    /**
     * One chat turn as the signed in Alice, straight through {@link AgentService}; the tools the model asked
     * for, in order, from {@link Recording}.
     */
    private Turn ask(Actor alice, JsonNode fixture, JsonNode library, String message) throws InterruptedException {
        ObjectNode body = ((ObjectNode) fixture.deepCopy()).put("message", message);
        body.set("gadgetLibrary", library);
        CALLS.clear();
        CountDownLatch done = new CountDownLatch(1);
        StringBuffer reply = new StringBuffer();
        AtomicReference<String> ended = new AtomicReference<>("out of time");
        SseEmitter emitter = new SseEmitter(0L) {
            @Override
            public void send(SseEmitter.SseEventBuilder event) {
                event.build().stream().map(ResponseBodyEmitter.DataWithMediaType::getData)
                        .filter(TextMessageContent.class::isInstance)
                        .forEach(text -> reply.append(((TextMessageContent) text).delta()));
            }

            @Override
            public synchronized void complete() {
                ended.set("finished");
                done.countDown();
            }

            @Override
            public synchronized void completeWithError(Throwable failure) {
                ended.set("failed: " + failure);
                done.countDown();
            }
        };
        agent.chatStream(json.treeToValue(body, AgentRequest.class), alice, emitter);
        done.await(3, TimeUnit.MINUTES);
        synchronized (CALLS) {
            return new Turn(List.copyOf(CALLS), reply.toString(), ended.get());
        }
    }

    /** The fixture's board, made for Alice with its gadgets, so reading and reshaping it works for real. */
    static Board salesBoard(BoardService boards, Actor alice, JsonNode fixture) {
        return ActingAs.actor(alice, () -> {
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
        });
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

    private void write(Map<String, Object> summary, Map<String, int[]> groups, List<Map<String, Object>> results)
            throws IOException {
        Files.createDirectories(OUTPUT);
        Files.writeString(OUTPUT.resolve(LABEL + ".json"), json.writerWithDefaultPrettyPrinter().writeValueAsString(summary));
        StringBuilder markdown = new StringBuilder("%s, %s, %s runs per prompt%n%n".formatted(LABEL, summary.get("model"), RUNS));
        markdown.append("| Requests | Right tools | Right tools and complete reply |\n| --- | --- | --- |\n");
        groups.forEach((group, tally) -> markdown.append("| %s | %s | %s |%n".formatted(group, ratio(tally[2], tally[1]),
                ratio(tally[3], tally[1]))));
        markdown.append("| **all** | %s | %s |%n%nRepeated calls: %s%n%nMisses:%n%n".formatted(
                summary.get("accuracyOnAchievable"), summary.get("complete"), summary.get("repeatedCalls")));
        results.stream().filter(result -> !(Boolean) result.get("complete")).forEach(result -> markdown.append(
                "- %s (run %s): called %s%s%n".formatted(result.get("prompt"), result.get("run"), result.get("called"),
                        (Boolean) result.get("correct") ? ", but the reply left something out" : "")));
        Files.writeString(OUTPUT.resolve(LABEL + ".md"), markdown);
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

        /** The tool's name, with the data view it reads when it is {@code answer_with_gadget}. */
        private static String named(String tool, String arguments) {
            if (!"answer_with_gadget".equals(tool)) {
                return tool;
            }
            try {
                return tool + ":" + JsonMapper.builder().build().readTree(arguments).path("view").asString("");
            } catch (JacksonException notJson) {
                return tool;
            }
        }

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
                            .forEach(call -> CALLS.add(named(call.name(), call.arguments()))));
                    return delegate.executeToolCalls(prompt, response);
                }
            };
        }
    }
}
