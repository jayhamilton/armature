package com.addf.backend.armature.help.internal;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaEmbeddingOptions;

/**
 * An embedding model served by the Ollama the assistant may already chat with (SPEC-INC-18, 18b), such as
 * {@code nomic-embed-text}: nothing is added to the backend, but it works only where Ollama runs and has the model.
 */
@SecondaryAdapter
class OllamaEmbeddingSource implements EmbeddingSource {

    private final OllamaApi api;
    private final String model;

    OllamaEmbeddingSource(OllamaApi api, String model) {
        this.api = api;
        this.model = model;
    }

    @Override
    public String name() {
        return "ollama-" + model.replaceAll("[^A-Za-z0-9.-]", "-");
    }

    @Override
    public Embedder open() {
        OllamaEmbeddingModel embedding = OllamaEmbeddingModel.builder().ollamaApi(api)
                .options(OllamaEmbeddingOptions.builder().model(model).build()).build();
        embedding.embed("ready?");
        return embedding::embed;
    }
}
