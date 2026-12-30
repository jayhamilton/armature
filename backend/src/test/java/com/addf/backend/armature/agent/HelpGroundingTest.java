package com.addf.backend.armature.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.agent.agui.CustomEvent;
import com.addf.backend.armature.agent.agui.RunError;
import com.addf.backend.armature.agent.agui.RunFinished;
import com.addf.backend.armature.agent.agui.TextMessageContent;
import com.addf.backend.armature.help.HelpSearch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Answers grounded in the guides (SPEC-INC-18, 18c), with a scripted model, so no model is needed: help a question
 * gets before the model is asked, the Sources card, links to sections that do not exist, and answers with no model.
 */
@Import(HelpGroundingTest.Scripted.class)
class HelpGroundingTest extends ApiTest {

    @Autowired
    AgentService agent;

    @Autowired
    HelpSearch help;

    @Autowired
    Script script;

    private final JsonMapper json = JsonMapper.shared();

    @BeforeEach
    void reset() {
        script.reply.set("Yes.");
        script.fail.set(false);
        script.prompts.clear();
    }

    @Test
    void aQuestionAboutArmatureGetsTheGuideBeforeTheModelIsAskedAndAChangeDoesNot() {
        run("How do I share a board with someone?");
        assertThat(script.lastSystemPrompt()).contains("Help that may answer this")
                .contains("/help/tasks/share-a-board");

        run("Add a bar chart to my board");
        assertThat(script.lastSystemPrompt()).doesNotContain("Help that may answer this");

        run("What is the weather in Paris?");
        assertThat(script.lastSystemPrompt()).doesNotContain("Help that may answer this");
    }

    @Test
    void askingTheAssistantAboutAProblemGivesThatProblemsWholePage() {
        run("I got this problem: This board cannot be changed in its current state.\n"
                + "Its type is https://jayhamilton.github.io/armature/problems/board-read-only.\n"
                + "What does it mean, and what can I do about it?");
        assertThat(script.lastSystemPrompt()).contains("/help/problems/board-read-only#what-happened")
                .contains("/help/problems/board-read-only#what-you-can-do");
    }

    @Test
    void theSourcesCardListsRealSectionsAndNamesLinksToNone() throws Exception {
        script.reply.set("See [Share a board](/help/tasks/share-a-board#steps) and [this](/help/tasks/no-such-page).");
        Events events = stream("How do I share a board with someone?");

        JsonNode sources = events.sources().orElseThrow();
        assertThat(sources.at("/cited/0/href").asString()).isEqualTo("/help/tasks/share-a-board#steps");
        assertThat(sources.at("/cited/0/heading").asString()).isEqualTo("Share a board > Steps");
        assertThat(sources.at("/cited/0/topic").asString()).isEqualTo("tasks/share-a-board");
        assertThat(sources.at("/cited/0/anchor").asString()).isEqualTo("steps");
        assertThat(sources.at("/cited/0/site").asString()).isEqualTo("tasks/share-a-board#steps");
        assertThat(sources.findValuesAsString("href")).noneMatch(href -> href.contains("no-such-page"));
        assertThat(sources.at("/invalidLinks/0").asString()).isEqualTo("/help/tasks/no-such-page");
    }

    @Test
    void aWholeReplyLosesItsLinksToSectionsThatDoNotExist() {
        script.reply.set("See [Share a board](/help/tasks/share-a-board#steps) and [this page](/help/tasks/no-such-page).");
        AgentService.AssistantTurn turn = agent.run("How do I share a board with someone?", null, null);

        assertThat(turn.reply()).isEqualTo("See [Share a board](/help/tasks/share-a-board#steps) and this page.");
        assertThat(turn.parts()).anyMatch(part -> HelpSources.COMPONENT.equals(part.componentType()));
    }

    @Test
    void withNoModelAHelpQuestionIsAnsweredFromTheGuideAndAnythingElseIsAnError() throws Exception {
        script.fail.set(true);

        Events help = stream("How do I schedule a board digest?");
        assertThat(help.text()).startsWith("The assistant is not available right now. This is what the guide says:")
                .contains("](/help/tasks/schedule-a-board-digest");
        assertThat(help.events()).anyMatch(RunFinished.class::isInstance).noneMatch(RunError.class::isInstance);
        assertThat(help.sources()).isPresent();

        Events change = stream("Add a bar chart to my board");
        assertThat(change.events()).anyMatch(RunError.class::isInstance);
    }

    @Test
    void aQuestionAboutWhatIsInstalledIsLeftToTheTools() {
        assertThat(HelpQuestion.help(new AgentRequest("What capabilities are configured?", null, null, null, null), help,
                false)).isEmpty();
        assertThat(HelpQuestion.help(new AgentRequest("Which tools does the Status map give you?", null, null, null, null),
                help, false)).isEmpty();
    }

    @Test
    void theToolSelectionRequestsThatAreNotAboutHelpAreRarelyGivenHelp() throws Exception {
        List<String> given = new ArrayList<>();
        int asked = 0;
        try (InputStream in = getClass().getResourceAsStream("/agent/tool-selection/prompts.json")) {
            for (JsonNode prompt : json.readTree(in).get("prompts")) {
                String group = prompt.get("group").asString();
                if (group.equals("help")) {
                    continue;
                }
                asked++;
                String message = prompt.get("message").asString();
                if (!HelpQuestion.help(new AgentRequest(message, null, null, null, null), help, false).isEmpty()) {
                    given.add(group + ": " + message);
                }
            }
        }
        // Help put in the prompt of a request that needs a tool can distract a small model, so this stays rare.
        assertThat(given).as("of %d requests", asked).hasSizeLessThanOrEqualTo(asked / 10);
    }

    private void run(String message) {
        agent.run(message, null, null);
    }

    private Events stream(String message) throws InterruptedException {
        List<Object> events = new CopyOnWriteArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        agent.chatStream(new AgentRequest(message, null, null, null, null), null, new SseEmitter(0L) {
            @Override
            public void send(SseEmitter.SseEventBuilder event) {
                event.build().stream().map(ResponseBodyEmitter.DataWithMediaType::getData).forEach(events::add);
            }

            @Override
            public synchronized void complete() {
                done.countDown();
            }

            @Override
            public synchronized void completeWithError(Throwable failure) {
                done.countDown();
            }
        });
        assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
        return new Events(List.copyOf(events), json);
    }

    record Events(List<Object> events, JsonMapper json) {

        String text() {
            StringBuilder text = new StringBuilder();
            events.stream().filter(TextMessageContent.class::isInstance)
                    .forEach(event -> text.append(((TextMessageContent) event).delta()));
            return text.toString();
        }

        java.util.Optional<JsonNode> sources() {
            return events.stream().filter(CustomEvent.class::isInstance)
                    .map(event -> (AgentUiPart) ((CustomEvent) event).value())
                    .filter(part -> HelpSources.COMPONENT.equals(part.componentType()))
                    .map(part -> json.readTree(part.payload())).findFirst();
        }
    }

    /** What the scripted model says, whether it fails, and the system prompts it was given. */
    static class Script {
        final AtomicReference<String> reply = new AtomicReference<>("Yes.");
        final AtomicReference<Boolean> fail = new AtomicReference<>(false);
        final List<String> prompts = new CopyOnWriteArrayList<>();

        String lastSystemPrompt() {
            return prompts.getLast();
        }
    }

    @TestConfiguration
    static class Scripted {

        @Bean
        Script script() {
            return new Script();
        }

        @Bean
        @Primary
        ChatModel scriptedModel(Script script) {
            return new ChatModel() {
                @Override
                public ChatResponse call(Prompt prompt) {
                    script.prompts.add(prompt.getSystemMessage().getText());
                    if (script.fail.get()) {
                        throw new IllegalStateException("no model answers");
                    }
                    return new ChatResponse(List.of(new Generation(new AssistantMessage(script.reply.get()))));
                }

                @Override
                public Flux<ChatResponse> stream(Prompt prompt) {
                    try {
                        return Flux.just(call(prompt));
                    } catch (RuntimeException failed) {
                        return Flux.error(failed);
                    }
                }
            };
        }
    }
}
