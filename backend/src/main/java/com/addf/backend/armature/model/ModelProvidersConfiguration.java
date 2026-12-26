package com.addf.backend.armature.model;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Puts the model chain in place of the chat model Spring AI configures (SPEC-INC-10, 10d). Spring AI 2.0 configures
 * exactly one provider, chosen by {@code spring.ai.model.chat}; that one heads the chain under its own id, and any
 * other provider named in {@code armature.model.chain} is built here from the same properties Spring AI reads.
 *
 * <p>A paid provider joins only when it is named in the chain and its key is set; by default the chain is the one
 * configured provider, so nothing changes until a deployment asks for a fallback.
 */
@Configuration(proxyBeanMethods = false)
class ModelProvidersConfiguration {

    /** The beans Spring AI's chat autoconfigurations create, by the provider id each stands for. */
    static final Map<String, String> CONFIGURED = Map.of("ollamaChatModel", "ollama", "anthropicChatModel", "anthropic");

    @Bean
    static ModelMetrics modelMetrics(org.springframework.beans.factory.ObjectProvider<MeterRegistry> meters) {
        return new ModelMetrics(meters.getIfAvailable(SimpleMeterRegistry::new));
    }

    @Bean
    static BeanPostProcessor modelChain(BeanFactory beans, Environment environment) {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String name) {
                String configured = CONFIGURED.get(name);
                if (configured == null || !(bean instanceof ChatModel model)) {
                    return bean;
                }
                return chain(configured, model, beans, environment);
            }
        };
    }

    @Bean
    ModelChainHealthIndicator modelChainHealthIndicator(ChatModel model, ModelMetrics metrics) {
        FallbackChatModel chain = model instanceof FallbackChatModel fallback ? fallback
                : new FallbackChatModel(List.of(ModelProvider.of("configured", model)), metrics, Duration.ofSeconds(60));
        return new ModelChainHealthIndicator(chain, metrics);
    }

    static FallbackChatModel chain(String configured, ChatModel model, BeanFactory beans, Environment environment) {
        Logger log = LoggerFactory.getLogger(ModelProvidersConfiguration.class);
        ModelMetrics metrics = beans.getBean(ModelMetrics.class);
        List<String> ids = Arrays.stream(environment.getProperty("armature.model.chain", configured).split(","))
                .map(String::strip).filter(id -> !id.isEmpty()).toList();
        List<ModelProvider> providers = new ArrayList<>();
        for (String id : ids) {
            ChatModel provided = id.equals(configured) ? model : built(id, beans, environment);
            if (provided == null) {
                log.warn("Model provider '{}' is named in armature.model.chain but is not configured; left out", id);
                continue;
            }
            providers.add(new MeteredModelProvider(ModelProvider.of(id, provided), metrics));
        }
        if (providers.stream().noneMatch(provider -> provider.id().equals(configured))) {
            providers.addFirst(new MeteredModelProvider(ModelProvider.of(configured, model), metrics));
        }
        Duration timeout = environment.getProperty("armature.model.timeout", Duration.class, Duration.ofSeconds(60));
        FallbackChatModel chain = new FallbackChatModel(providers, metrics, timeout);
        log.info("Model chain: {} (timeout {})", chain.chain(), timeout);
        return chain;
    }

    /** A provider other than the one Spring AI configured, from the same properties; null when it cannot be built. */
    private static ChatModel built(String id, BeanFactory beans, Environment environment) {
        ToolCallingManager tools = beans.getBeanProvider(ToolCallingManager.class).getIfAvailable(
                () -> ToolCallingManager.builder().build());
        return switch (id) {
            case "ollama" -> OllamaChatModel.builder()
                    .ollamaApi(OllamaApi.builder()
                            .baseUrl(environment.getProperty("spring.ai.ollama.base-url", "http://localhost:11434"))
                            .build())
                    .options(OllamaChatOptions.builder()
                            .model(environment.getProperty("spring.ai.ollama.chat.model", "qwen3.5:4b")).build())
                    .toolCallingManager(tools)
                    .build();
            case "anthropic" -> {
                String key = environment.getProperty("spring.ai.anthropic.api-key", "");
                if (key.isBlank()) {
                    yield null;
                }
                AnthropicChatOptions.Builder options = AnthropicChatOptions.builder().apiKey(key);
                String chosen = environment.getProperty("spring.ai.anthropic.chat.model");
                if (chosen != null && !chosen.isBlank()) {
                    options.model(chosen);
                }
                yield AnthropicChatModel.builder().options(options.build()).toolCallingManager(tools).build();
            }
            default -> null;
        };
    }
}
