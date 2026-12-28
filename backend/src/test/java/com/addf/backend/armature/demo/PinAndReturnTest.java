package com.addf.backend.armature.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

import com.addf.backend.armature.agent.AgentToolCallRecorder;
import com.addf.backend.armature.agent.AgentTools;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.SignedInClients;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The plan's INC-05 outcome (SPEC-INC-05, 05b): ask a question, pin the answer, change the mock data,
 * and the pinned answer, and the gadget it became, show the new value. A real port, because the
 * answer's data view reads the demo services over HTTP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class PinAndReturnTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AgentTools tools;

    @Autowired
    private ActorResolver actors;

    @Autowired
    private DemoScenario scenario;

    private SignedInClients signedIn;
    private RestTestClient alice;

    @BeforeEach
    void alice() {
        signedIn = new SignedInClients(context);
        alice = signedIn.as(SignedInClients.ALICE);
        scenario.move(DemoStep.NORMAL);
    }

    @AfterEach
    void backToNormal() {
        scenario.move(DemoStep.NORMAL);
    }

    @Test
    void aPinnedAnswerFollowsAChangeInTheMockData() throws InterruptedException {
        JsonNode result = JSON.readTree(tools.answerWithGadget("How is my site doing?", "site-speed", null, null,
                context()));
        JsonNode pinned = alice.post().uri(result.get("answer").asString() + "/pin").exchange().expectStatus()
                .isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(pinned.at("/value/value").asString()).isEqualTo("Good");

        scenario.move(DemoStep.SLOWDOWN);

        JsonNode returned = eventually(pinned.get("href").asString(),
                read -> read.get("state").asString().equals("FRESH") && read.at("/value/value").asString().equals("Slow"));
        assertThat(returned.get("version").asLong()).isGreaterThan(1);
        JsonNode data = alice.get().uri(pinned.at("/gadgetInstance/href").asString() + "/data")
                .accept(MediaType.APPLICATION_JSON).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(data.at("/value/value").asString()).isEqualTo("Slow");
    }

    /** Reads the pinned answer until it matches, for up to 10 seconds: the refresh runs in the background. */
    private JsonNode eventually(String href, Predicate<JsonNode> matches) throws InterruptedException {
        Instant until = Instant.now().plus(Duration.ofSeconds(10));
        JsonNode read;
        do {
            read = alice.get().uri(href).exchange().expectStatus().isOk().expectBody(JsonNode.class).returnResult()
                    .getResponseBody();
            if (matches.test(read)) {
                return read;
            }
            Thread.sleep(100);
        } while (Instant.now().isBefore(until));
        throw new AssertionError("The pinned answer never matched; last read: " + read);
    }

    private ToolContext context() {
        Actor actor = actors.resolve(signedIn.userId(SignedInClients.ALICE), Map.of()).orElseThrow();
        Map<String, Object> values = new HashMap<>();
        values.put(AgentTools.RECORDER_KEY, new AgentToolCallRecorder());
        values.put(AgentTools.ACTOR_KEY, actor);
        return new ToolContext(values);
    }
}
