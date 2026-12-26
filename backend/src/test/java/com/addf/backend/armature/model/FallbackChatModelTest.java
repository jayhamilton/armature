package com.addf.backend.armature.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.boot.health.contributor.Status;
import reactor.core.publisher.Flux;

/**
 * The model chain (SPEC-INC-10, 10d) with fake providers only: nothing here reaches a real model, local or paid.
 */
class FallbackChatModelTest {

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final ModelMetrics metrics = new ModelMetrics(meters);

    @Test
    void aFailedProviderPassesTheTurnToTheNextAndTheFallbackIsCounted() {
        FakeModel local = FakeModel.failing("connection refused");
        FakeModel hosted = FakeModel.answering("from hosted");
        FallbackChatModel chain = chain(Duration.ofSeconds(5), provider("ollama", local), provider("anthropic", hosted));

        assertThat(text(chain.call(new Prompt("hello")))).isEqualTo("from hosted");
        assertThat(local.calls.get()).isOne();
        assertThat(meters.counter("armature.model.fallbacks", "from", "ollama", "to", "anthropic").count()).isOne();
        assertThat(meters.counter("armature.model.requests", "provider", "ollama", "outcome", "failed").count()).isOne();
        assertThat(meters.counter("armature.model.requests", "provider", "anthropic", "outcome", "succeeded").count())
                .isOne();
        assertThat(metrics.fallbackRate()).isEqualTo(1.0);
    }

    @Test
    void theFirstProviderAnsweringMeansNoFallbackAndTheNextIsNeverAsked() {
        FakeModel hosted = FakeModel.answering("from hosted");
        FallbackChatModel chain = chain(Duration.ofSeconds(5), provider("ollama", FakeModel.answering("local")),
                provider("anthropic", hosted));

        assertThat(text(chain.call(new Prompt("hello")))).isEqualTo("local");
        assertThat(hosted.calls.get()).isZero();
        assertThat(meters.find("armature.model.fallbacks").counter()).isNull();
        assertThat(metrics.fallbackRate()).isZero();
    }

    @Test
    void aProviderTooSlowWhileAnotherCanBeTriedPassesTheTurnOn() {
        FallbackChatModel chain = chain(Duration.ofMillis(200), provider("ollama", FakeModel.slow(Duration.ofSeconds(5))),
                provider("anthropic", FakeModel.answering("in time")));

        assertThat(text(chain.call(new Prompt("hello")))).isEqualTo("in time");
        assertThat(meters.counter("armature.model.fallbacks", "from", "ollama", "to", "anthropic").count()).isOne();
    }

    @Test
    void theLastProviderTakesAsLongAsItNeeds() {
        FallbackChatModel chain = chain(Duration.ofMillis(50), provider("ollama", FakeModel.slow(Duration.ofMillis(300))));
        assertThat(text(chain.call(new Prompt("hello")))).isEqualTo("slow");
    }

    @Test
    void whenEveryProviderFailsTheLastFailureReachesTheCaller() {
        FallbackChatModel chain = chain(Duration.ofSeconds(5), provider("ollama", FakeModel.failing("down")),
                provider("anthropic", FakeModel.failing("no credit")));
        assertThatThrownBy(() -> chain.call(new Prompt("hello"))).hasMessageContaining("no credit");
    }

    @Test
    void aStreamFallsBackBeforeItsFirstTokenButNeverAfter() {
        FallbackChatModel before = chain(Duration.ofSeconds(5), provider("ollama", FakeModel.failing("down")),
                provider("anthropic", FakeModel.answering("Hello", " there")));
        assertThat(before.stream(new Prompt("hi")).map(FallbackChatModelTest::text).collectList().block())
                .containsExactly("Hello", " there");
        assertThat(meters.counter("armature.model.fallbacks", "from", "ollama", "to", "anthropic").count()).isOne();

        FakeModel hosted = FakeModel.answering("never");
        FallbackChatModel after = chain(Duration.ofSeconds(5), provider("ollama", FakeModel.breakingAfterFirstToken()),
                provider("anthropic", hosted));
        assertThatThrownBy(() -> after.stream(new Prompt("hi")).collectList().block()).hasMessageContaining("cut off");
        assertThat(hosted.calls.get()).as("half an answer is not finished by another model").isZero();
    }

    @Test
    void aStreamWhoseFirstTokenIsLatePassesOn() {
        FallbackChatModel chain = chain(Duration.ofMillis(200), provider("ollama", FakeModel.slow(Duration.ofSeconds(5))),
                provider("anthropic", FakeModel.answering("quick")));
        assertThat(chain.stream(new Prompt("hi")).map(FallbackChatModelTest::text).collectList().block())
                .containsExactly("quick");
    }

    @Test
    void oneProvidersOwnOptionsAreKeptAndSeveralShareNeutralOnes() {
        FakeModel local = FakeModel.answering("x");
        assertThat(chain(Duration.ofSeconds(1), provider("ollama", local)).getOptions())
                .isSameAs(local.options);
        assertThat(chain(Duration.ofSeconds(1), provider("ollama", local), provider("anthropic", FakeModel.answering("y")))
                .getOptions().getModel()).isNull();
    }

    @Test
    void theChatClientAsksOneProviderForItsOwnModel() {
        FakeModel local = FakeModel.answering("hello");
        ChatClient client = ChatClient.create(chain(Duration.ofSeconds(5), provider("ollama", local)));

        assertThat(client.prompt().user("hi").stream().content().collectList().block()).containsExactly("hello");
        assertThat(local.lastPrompt.getOptions().getModel()).isEqualTo("fake");
    }

    @Test
    void eachOfSeveralProvidersGetsItsOwnModelAndThePromptsTools() {
        FakeModel local = FakeModel.failing("down")
                .with(OllamaChatOptions.builder().model("local-model").numCtx(4096).build());
        FakeModel hosted = FakeModel.answering("from hosted")
                .with(AnthropicChatOptions.builder().model("hosted-model").maxTokens(321).build());
        ChatClient client = ChatClient.create(
                chain(Duration.ofSeconds(5), provider("ollama", local), provider("anthropic", hosted)));
        ToolCallback tool = FunctionToolCallback.builder("lookup", (String input) -> input)
                .description("Looks something up").inputType(String.class).build();
        ChatClient.ChatClientRequestSpec request = client.prompt().user("hi").toolCallbacks(tool)
                .toolContext(Map.of("who", "alice"));

        assertThat(request.stream().content().collectList().block()).containsExactly("from hosted");
        assertOwnOptionsWithTools(local, hosted);

        local.lastPrompt = null;
        hosted.lastPrompt = null;
        assertThat(request.call().content()).isEqualTo("from hosted");
        assertOwnOptionsWithTools(local, hosted);
    }

    private static void assertOwnOptionsWithTools(FakeModel local, FakeModel hosted) {
        assertThat(local.lastPrompt.getOptions()).isInstanceOfSatisfying(OllamaChatOptions.class, options -> {
            assertThat(options.getModel()).isEqualTo("local-model");
            assertThat(options.getNumCtx()).isEqualTo(4096);
        });
        assertThat(hosted.lastPrompt.getOptions()).isInstanceOfSatisfying(AnthropicChatOptions.class, options -> {
            assertThat(options.getModel()).isEqualTo("hosted-model");
            assertThat(options.getMaxTokens()).isEqualTo(321);
        });
        for (FakeModel model : List.of(local, hosted)) {
            ToolCallingChatOptions options = (ToolCallingChatOptions) model.lastPrompt.getOptions();
            assertThat(options.getToolCallbacks()).extracting(tool -> tool.getToolDefinition().name())
                    .containsExactly("lookup");
            assertThat(options.getToolContext()).containsEntry("who", "alice");
        }
    }

    @Test
    void theHealthIsDegradedWhenFallingBackBecomesUsual() {
        FallbackChatModel chain = chain(Duration.ofSeconds(5), provider("ollama", FakeModel.failingEvery(2)),
                provider("anthropic", FakeModel.answering("ok")));
        ModelChainHealthIndicator health = new ModelChainHealthIndicator(chain, metrics);
        assertThat(health.health().getStatus()).isEqualTo(Status.UP);

        for (int turn = 0; turn < 10; turn++) {
            chain.call(new Prompt("hello"));
        }
        assertThat(metrics.fallbackRate()).isEqualTo(0.5);
        assertThat(health.health().getStatus()).isEqualTo(ModelChainHealthIndicator.DEGRADED);
        assertThat(health.health().getDetails()).containsEntry("chain", List.of("ollama", "anthropic"));
    }

    private FallbackChatModel chain(Duration timeout, ModelProvider... providers) {
        return new FallbackChatModel(List.of(providers), metrics, timeout);
    }

    private ModelProvider provider(String id, ChatModel model) {
        return new MeteredModelProvider(ModelProvider.of(id, model), metrics);
    }

    private static String text(ChatResponse response) {
        return response.getResult().getOutput().getText();
    }

    /** A provider that answers, fails, or takes its time, as told. */
    private static final class FakeModel implements ChatModel {

        final AtomicInteger calls = new AtomicInteger();
        volatile Prompt lastPrompt;
        ChatOptions options = ChatOptions.builder().model("fake").build();
        private final java.util.function.IntFunction<Flux<ChatResponse>> behaviour;

        private FakeModel(java.util.function.IntFunction<Flux<ChatResponse>> behaviour) {
            this.behaviour = behaviour;
        }

        FakeModel with(ChatOptions own) {
            this.options = own;
            return this;
        }

        static FakeModel answering(String... tokens) {
            return new FakeModel(call -> Flux.fromArray(tokens).map(FakeModel::response));
        }

        static FakeModel failing(String why) {
            return new FakeModel(call -> Flux.error(new IllegalStateException(why)));
        }

        static FakeModel failingEvery(int nth) {
            return new FakeModel(call -> call % nth == 0 ? Flux.error(new IllegalStateException("down"))
                    : Flux.just(response("ok")));
        }

        static FakeModel slow(Duration delay) {
            return new FakeModel(call -> Flux.just(response("slow")).delaySequence(delay));
        }

        static FakeModel breakingAfterFirstToken() {
            return new FakeModel(call -> Flux.concat(Flux.just(response("Hel")),
                    Flux.error(new IllegalStateException("cut off"))));
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            lastPrompt = prompt;
            int call = calls.incrementAndGet();
            List<ChatResponse> tokens = behaviour.apply(call).collectList().block();
            String text = tokens.stream().map(FallbackChatModelTest::text).reduce("", String::concat);
            return response(text);
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            lastPrompt = prompt;
            return Flux.defer(() -> behaviour.apply(calls.incrementAndGet()));
        }

        @Override
        public ChatOptions getOptions() {
            return options;
        }

        private static ChatResponse response(String text) {
            return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
        }
    }
}
