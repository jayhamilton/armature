package com.addf.backend.armature.help.internal;

import java.nio.file.Path;
import java.util.Locale;

import com.addf.backend.armature.help.HelpCatalog;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;

/**
 * The help search's embedding model, from {@code armature.help.embedding.*} (SPEC-INC-18, 18b):
 * {@code provider} is {@code onnx} (the default, run inside the backend), {@code ollama}, or {@code none}
 * (keywords only). The model is opened once the application is ready, in the background.
 */
@Configuration(proxyBeanMethods = false)
class HelpSearchConfiguration {

    @Bean
    SemanticRetriever semanticRetriever(HelpCatalog catalog,
            @Value("${armature.help.embedding.provider:onnx}") String provider,
            @Value("${armature.help.embedding.model:}") String model,
            @Value("${armature.help.embedding.model-sha256:}") String modelSha256,
            @Value("${armature.help.embedding.tokenizer:}") String tokenizer,
            @Value("${armature.help.embedding.tokenizer-sha256:}") String tokenizerSha256,
            @Value("${armature.help.embedding.ollama-model:nomic-embed-text}") String ollamaModel,
            @Value("${armature.help.embedding.cache:${java.io.tmpdir}/armature-help}") String cache,
            ObjectProvider<OllamaApi> ollama) {
        Path cacheDir = Path.of(cache);
        EmbeddingSource source = switch (provider.strip().toLowerCase(Locale.ROOT)) {
            case "onnx" -> new OnnxEmbeddingSource(model, modelSha256, tokenizer, tokenizerSha256, cacheDir);
            case "ollama" -> new OllamaEmbeddingSource(ollama.getObject(), ollamaModel);
            case "none", "" -> null;
            default -> throw new IllegalArgumentException("armature.help.embedding.provider must be onnx, ollama, "
                    + "or none, not " + provider);
        };
        return new SemanticRetriever(catalog, source, cacheDir,
                task -> Thread.ofPlatform().daemon().name("help-embeddings").start(task));
    }

    @Bean
    HelpSearchHealthIndicator helpSearchHealthIndicator(SemanticRetriever semantic) {
        return new HelpSearchHealthIndicator(semantic);
    }

    /** Starts the search by meaning once Armature is up, so starting up never waits for a download. */
    @Bean
    Starter helpSearchStarter(SemanticRetriever semantic) {
        return new Starter(semantic);
    }

    record Starter(SemanticRetriever semantic) {

        @EventListener(ApplicationReadyEvent.class)
        public void start() {
            semantic.start();
        }
    }
}
