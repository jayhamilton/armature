package com.addf.backend.armature.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;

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
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Ask, answer (SPEC-INC-05, 05a): the assistant answers a question about the demo services from a data
 * view, and the answer is a resource with the gadget and the data it read. A real port, because the
 * views read the demo services over HTTP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.ai.ollama.init.pull-model-strategy=never")
class AnswerWithDataTest {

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
    private AgentToolCallRecorder recorder;

    @BeforeEach
    void alice() {
        signedIn = new SignedInClients(context);
        alice = signedIn.as(SignedInClients.ALICE);
        recorder = new AgentToolCallRecorder();
    }

    @AfterEach
    void backToNormal() {
        scenario.move(DemoStep.NORMAL);
    }

    @Test
    void aQuestionAboutTheHostingIsAnsweredWithItsGadgetAndData() {
        scenario.move(DemoStep.SLOWDOWN);
        JsonNode result = JSON.readTree(tools.answerWithGadget("How is my site doing?", "site-speed", null, null,
                context()));

        assertThat(result.get("data").asString()).contains("Slow");
        assertThat(recorder.parts()).singleElement().satisfies(part -> {
            assertThat(part.componentType()).isEqualTo("answer");
            assertThat(JSON.readTree(part.payload()).get("href").asString()).isEqualTo(result.get("answer").asString());
        });

        JsonNode answer = alice.get().uri(result.get("answer").asString()).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(answer.get("question").asString()).isEqualTo("How is my site doing?");
        assertThat(answer.at("/gadget/type").asString()).isEqualTo("StatisticComponent");
        assertThat(answer.at("/gadget/title").asString()).isEqualTo("Site speed");
        assertThat(answer.at("/gadget/properties/gadget/componentType").asString()).isEqualTo("StatisticComponent");
        assertThat(answer.at("/gadget/properties/dataSource/endpoint/id").asString()).isEqualTo("demo-hosting");
        assertThat(answer.at("/value/value").asString()).isEqualTo("Slow");
    }

    @Test
    void aViewCanBeShownInAnotherGadgetWithItsOwnTitle() {
        JsonNode result = JSON.readTree(tools.answerWithGadget("What am I paying for?", "billing-charges",
                "This month's charges", "PieChartComponent", context()));
        JsonNode answer = alice.get().uri(result.get("answer").asString()).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(answer.at("/gadget/type").asString()).isEqualTo("PieChartComponent");
        assertThat(answer.at("/gadget/title").asString()).isEqualTo("This month's charges");
        assertThat(answer.at("/value/0/name").asString()).isEqualTo("Website hosting");
    }

    private ToolContext context() {
        Actor actor = actors.resolve(signedIn.userId(SignedInClients.ALICE), Map.of()).orElseThrow();
        Map<String, Object> values = new HashMap<>();
        values.put(AgentTools.RECORDER_KEY, recorder);
        values.put(AgentTools.ACTOR_KEY, actor);
        return new ToolContext(values);
    }
}
