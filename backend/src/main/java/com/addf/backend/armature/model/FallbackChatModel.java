package com.addf.backend.armature.model;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * The one chat model the assistant talks to (SPEC-INC-10, 10d): it asks each provider in turn, and a provider that
 * fails, or takes longer than the timeout while there is another to try, passes the turn to the next. A streamed answer falls back only before its
 * first token, so a person never reads half an answer from one model and the rest from another (decision 7).
 *
 * <h2>Pattern</h2>
 * Chain of Responsibility: each provider answers, or passes the turn on.
 *
 * <h2>Principle</h2>
 * Open/closed: a new provider joins the chain by configuration; neither this class nor the assistant changes.
 *
 * <h2>Why here</h2>
 * MODEL_INTEGRATION Phase 3's exit criterion: stopping the local model mid session degrades to the next provider
 * without an error the person sees, and the switch is counted ({@link ModelMetrics}).
 *
 * <h2>How to extend</h2>
 * Add a {@link ModelProvider} and name it in {@code armature.model.chain}.
 *
 * <h2>See also</h2>
 * {@code docs/patterns/chain-of-responsibility.md}, {@code docs/agent/model-fallback.md}.
 */
@DesignPattern(pattern = Pattern.CHAIN_OF_RESPONSIBILITY, role = "Client",
        doc = "docs/patterns/chain-of-responsibility.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "Providers join by configuration.")
public final class FallbackChatModel implements ChatModel {

    private static final Logger log = LoggerFactory.getLogger(FallbackChatModel.class);

    private final List<ModelProvider> providers;
    private final ModelMetrics metrics;
    private final Duration timeout;
    private final Executor calls = Executors.newVirtualThreadPerTaskExecutor();

    /**
     * @param providers in the order they are tried; each already metered
     * @param timeout how long a provider may take to answer a call, or to send a stream's first token
     */
    public FallbackChatModel(List<ModelProvider> providers, ModelMetrics metrics, Duration timeout) {
        if (providers.isEmpty()) {
            throw new IllegalArgumentException("The model chain needs at least one provider");
        }
        this.providers = List.copyOf(providers);
        this.metrics = metrics;
        this.timeout = timeout;
    }

    public List<String> chain() {
        return providers.stream().map(ModelProvider::id).toList();
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        RuntimeException last = null;
        for (int index = 0; index < providers.size(); index++) {
            ModelProvider provider = providers.get(index);
            try {
                // The timeout matters only when there is someone to pass to; the last provider takes as long as it needs.
                ChatResponse response = index + 1 < providers.size() ? callWithin(provider, prompt)
                        : provider.chatModel().call(promptFor(provider, prompt));
                metrics.turn(index > 0);
                return response;
            } catch (RuntimeException failure) {
                last = failure;
                passOn(index, failure);
            }
        }
        metrics.turn(providers.size() > 1);
        throw last;
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return streamFrom(0, prompt);
    }

    private Flux<ChatResponse> streamFrom(int index, Prompt prompt) {
        ModelProvider provider = providers.get(index);
        AtomicBoolean started = new AtomicBoolean();
        boolean last = index == providers.size() - 1;
        Flux<ChatResponse> streamed = provider.chatModel().stream(promptFor(provider, prompt));
        // Only the first token has to come within the timeout, and only when there is a next provider to try.
        Flux<ChatResponse> answer = (last ? streamed : streamed.timeout(Mono.delay(timeout), first -> Mono.never()))
                .doOnNext(token -> {
                    if (started.compareAndSet(false, true)) {
                        metrics.turn(index > 0);
                    }
                });
        if (last) {
            return answer.doOnError(failure -> {
                if (!started.get()) {
                    metrics.turn(providers.size() > 1);
                }
            });
        }
        return answer.onErrorResume(failure -> !started.get(), failure -> {
            passOn(index, failure);
            return streamFrom(index + 1, prompt);
        });
    }

    /**
     * With one provider, its own options, exactly as before the chain. With several, options with no provider's model
     * in them, so each answers with its own model and settings; the tools and their context still travel with the
     * prompt. {@code ChatClient} reads this one; the older {@code getDefaultOptions} answers with it too.
     */
    @Override
    public ChatOptions getOptions() {
        return providers.size() == 1 ? providers.getFirst().chatModel().getOptions()
                : ToolCallingChatOptions.builder().build();
    }

    /**
     * The prompt as one provider of several gets it: that provider's own options, with the prompt's tools and settings
     * added. Spring AI's models use a prompt's options as they are and refuse one that names no model, so the neutral
     * options from {@link #getOptions()} cannot go to a provider directly.
     */
    private Prompt promptFor(ModelProvider provider, Prompt prompt) {
        if (providers.size() == 1) {
            return prompt;
        }
        ChatOptions own = provider.chatModel().getOptions();
        ChatOptions asked = prompt.getOptions();
        return new Prompt(prompt.getInstructions(),
                asked == null ? own : own.mutate().combineWith(asked.mutate()).build());
    }

    private ChatResponse callWithin(ModelProvider provider, Prompt prompt) {
        CompletableFuture<ChatResponse> answer = CompletableFuture.supplyAsync(
                () -> provider.chatModel().call(promptFor(provider, prompt)), calls);
        try {
            return answer.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException late) {
            answer.cancel(true);
            throw new ModelTimeoutException(provider.id(), timeout);
        } catch (ExecutionException failed) {
            throw failed.getCause() instanceof RuntimeException runtime ? runtime
                    : new IllegalStateException(failed.getCause());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for " + provider.id(), interrupted);
        }
    }

    private void passOn(int index, Throwable failure) {
        if (index + 1 < providers.size()) {
            String from = providers.get(index).id();
            String to = providers.get(index + 1).id();
            metrics.fellBack(from, to);
            log.warn("Model provider {} failed ({}); trying {}", from, failure.toString(), to);
        }
    }

    /** A provider took longer than the chain's timeout. */
    public static final class ModelTimeoutException extends RuntimeException {

        ModelTimeoutException(String provider, Duration timeout) {
            super("The model provider '" + provider + "' did not answer within " + timeout.toSeconds() + " s");
        }
    }
}
