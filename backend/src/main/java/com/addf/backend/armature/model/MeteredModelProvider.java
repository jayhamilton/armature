package com.addf.backend.armature.model;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

/**
 * A provider whose every request is counted and timed (SPEC-INC-10, 10d).
 *
 * <h2>Pattern</h2>
 * Decorator: the same {@link ModelProvider}, whose model also records each request's outcome and duration.
 *
 * <h2>Principle</h2>
 * Single responsibility: providers answer, the fallback chooses, this counts.
 *
 * <h2>Why here</h2>
 * MODEL_INTEGRATION's second trap: a fallback chain can quietly send every request to a paid provider. Counting each
 * provider's requests is how an operator sees that happen.
 *
 * <h2>How to extend</h2>
 * Another duty around every request (tracing, a budget) is another decorator around this one.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/decorator.md}, {@link FallbackChatModel}.
 */
@DesignPattern(pattern = Pattern.DECORATOR, role = "Decorator", doc = "docs/patterns/decorator.md")
@SolidPrinciple(value = Principle.SINGLE_RESPONSIBILITY, note = "Counts and times; neither answers nor chooses.")
public final class MeteredModelProvider implements ModelProvider {

    private final ModelProvider provider;
    private final ModelMetrics metrics;
    private final ChatModel metered;

    public MeteredModelProvider(ModelProvider provider, ModelMetrics metrics) {
        this.provider = provider;
        this.metrics = metrics;
        this.metered = new Metered();
    }

    @Override
    public String id() {
        return provider.id();
    }

    @Override
    public ChatModel chatModel() {
        return metered;
    }

    private final class Metered implements ChatModel {

        @Override
        public ChatResponse call(Prompt prompt) {
            long started = System.nanoTime();
            try {
                ChatResponse response = provider.chatModel().call(prompt);
                metrics.request(id(), "succeeded", since(started));
                return response;
            } catch (RuntimeException failure) {
                metrics.request(id(), "failed", since(started));
                throw failure;
            }
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            AtomicBoolean recorded = new AtomicBoolean();
            return Flux.defer(() -> {
                long started = System.nanoTime();
                return provider.chatModel().stream(prompt)
                        .doOnComplete(() -> once(recorded, "succeeded", started))
                        .doOnError(failure -> once(recorded, "failed", started))
                        .doOnCancel(() -> once(recorded, "cancelled", started));
            });
        }

        @Override
        public ChatOptions getDefaultOptions() {
            return provider.chatModel().getDefaultOptions();
        }

        private void once(AtomicBoolean recorded, String outcome, long started) {
            if (recorded.compareAndSet(false, true)) {
                metrics.request(id(), outcome, since(started));
            }
        }

        private static Duration since(long started) {
            return Duration.ofNanos(System.nanoTime() - started);
        }
    }
}
