package com.addf.backend.armature.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * How the chain is put together from configuration (SPEC-INC-10, 10d). Building a provider calls nothing, so these
 * run with no model at all.
 */
class ModelChainConfigurationTest {

    @Nested
    @SpringBootTest(properties = "spring.ai.ollama.init.pull-model-strategy=never")
    class ByDefault {

        @Autowired
        ChatModel model;

        @Test
        void theChainIsTheOneConfiguredProviderAndNothingPaid() {
            assertThat(model).isInstanceOf(FallbackChatModel.class);
            assertThat(((FallbackChatModel) model).chain()).containsExactly("ollama");
        }
    }

    @Nested
    @SpringBootTest(properties = { "spring.ai.ollama.init.pull-model-strategy=never",
            "armature.model.chain=ollama,anthropic" })
    class AnthropicNamedWithoutAKey {

        @Autowired
        ChatModel model;

        @Test
        void isLeftOut() {
            assertThat(((FallbackChatModel) model).chain()).containsExactly("ollama");
        }
    }

    @Nested
    @SpringBootTest(properties = { "spring.ai.ollama.init.pull-model-strategy=never",
            "armature.model.chain=ollama,anthropic", "spring.ai.anthropic.api-key=not-a-real-key" })
    class AnthropicNamedWithAKey {

        @Autowired
        ChatModel model;

        @Test
        void followsTheLocalModel() {
            assertThat(((FallbackChatModel) model).chain()).containsExactly("ollama", "anthropic");
        }
    }
}
