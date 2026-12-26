package com.addf.backend.armature.model;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.ai.chat.model.ChatModel;

/**
 * One place the assistant's model can run: a local Ollama, Anthropic, or later an OpenAI compatible gateway.
 *
 * <h2>Pattern</h2>
 * Strategy: each provider is one way to answer a prompt, chosen and ordered by configuration.
 *
 * <h2>Principle</h2>
 * Dependency inversion: the fallback and the assistant depend on this and on Spring AI's {@link ChatModel}, never on
 * a provider's own classes.
 *
 * <h2>Why here</h2>
 * MODEL_INTEGRATION Phase 3: a provider that fails must not take the assistant down, so there are several, tried in
 * an order the deployment sets.
 *
 * <h2>How to extend</h2>
 * Build the provider's {@link ChatModel} in {@code ModelProvidersConfiguration} under a new id, and name that id in
 * {@code armature.model.chain}.
 *
 * <h2>See also</h2>
 * {@link FallbackChatModel}, {@code docs/agent/model-fallback.md}.
 */
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "Strategy", doc = "docs/patterns/strategy-registry.md")
@SolidPrinciple(value = Principle.DEPENDENCY_INVERSION, note = "The assistant sees a ChatModel, never a provider.")
public interface ModelProvider {

    /** The provider's id in {@code armature.model.chain}: {@code ollama}, {@code anthropic}. */
    String id();

    ChatModel chatModel();

    /** A provider over a model Spring AI or Armature built. */
    static ModelProvider of(String id, ChatModel model) {
        return new ModelProvider() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public ChatModel chatModel() {
                return model;
            }
        };
    }
}
