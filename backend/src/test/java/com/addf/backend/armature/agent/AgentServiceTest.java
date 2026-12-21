package com.addf.backend.armature.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The real {@code /api/agent/chat} path against the local Ollama model (INC-03b tools). Tagged
 * {@code live-model} and excluded from the default build, because a real model's answers vary; skipped
 * when Ollama is not running. Run with {@code ./mvnw test -Dgroups=live-model -DexcludedGroups=}. How well
 * the model picks its tools across many requests is {@code ToolSelectionEvaluation}'s job, not this test's.
 */
@Tag("live-model")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AgentServiceTest {

    @LocalServerPort
    private int port;

    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeAll
    static void ollamaMustBeRunning() {
        Assumptions.assumeTrue(ollamaAnswers(), "Ollama is not running on localhost:11434");
    }

    @Test
    void aQuestionAboutAnErrorSearchesHelp() throws Exception {
        List<String> tools = toolsCalled(chat("What does the board-read-only problem mean?"));
        assertThat(tools).contains("search_help");
    }

    @Test
    void smallTalkCallsNoTool() throws Exception {
        assertThat(toolsCalled(chat("Hi there!"))).isEmpty();
    }

    private String chat(String message) throws Exception {
        String body = json.writeValueAsString(java.util.Map.of("message", message));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/agent/chat"))
                .timeout(Duration.ofMinutes(2)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).body();
    }

    private List<String> toolsCalled(String sse) {
        List<String> names = new ArrayList<>();
        for (String frame : sse.split("\n\n")) {
            String line = frame.strip();
            if (line.startsWith("data:")) {
                JsonNode event = json.readTree(line.substring("data:".length()).strip());
                if (event.path("type").asString().equals("TOOL_CALL_START")) {
                    names.add(event.path("toolCallName").asString());
                }
            }
        }
        return names;
    }

    private static boolean ollamaAnswers() {
        try {
            return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://localhost:11434/api/tags"))
                    .timeout(Duration.ofSeconds(2)).build(), HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
        } catch (Exception unreachable) {
            return false;
        }
    }
}
