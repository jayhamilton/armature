package com.addf.backend.armature.help.internal;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

/**
 * Where the help search's embedding model comes from (SPEC-INC-18, 18b): a small model run inside the backend
 * ({@link OnnxEmbeddingSource}, the default) or one served by Ollama ({@link OllamaEmbeddingSource}), chosen by
 * {@code armature.help.embedding.provider}. With {@code none} there is no source and the search uses keywords only.
 */
@SecondaryPort
interface EmbeddingSource {

    /** The model's name, which keys the cache of vectors, so a new model never reads another's vectors. */
    String name();

    /** The model, ready to embed; may take a while (a download, a load) and may fail. */
    Embedder open() throws Exception;
}
