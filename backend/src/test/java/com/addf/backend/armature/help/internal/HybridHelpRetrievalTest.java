package com.addf.backend.armature.help.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import com.addf.backend.armature.help.HelpCatalog;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * The whole help search, keywords and meaning merged, against the fixed questions (SPEC-INC-18, 18b), with the real
 * embedding model run inside the JVM. Tagged {@code help-semantic}: it downloads the model (about 90 MB) once, so it is
 * left out of the ordinary build and runs in its own CI job, which keeps the model between runs:
 *
 * <pre>./mvnw test -Dgroups=help-semantic -DexcludedGroups= -Dtest=HybridHelpRetrievalTest</pre>
 *
 * <p>{@code -Dhelp.model.cache=<folder>} says where the model and the vectors are kept (default {@code target/help-model}).
 * Nobody needs to run it on their own machine: its numbers are in {@code docs/agent/help-retrieval.md}.
 */
@Tag("help-semantic")
class HybridHelpRetrievalTest {

    static final String MODEL = "https://media.githubusercontent.com/media/spring-projects/spring-ai/refs/tags/v2.0.0/"
            + "models/spring-ai-transformers/src/main/resources/onnx/all-MiniLM-L6-v2/model.onnx";
    static final String SHA256 = "e3dde332c13808c718680e7bf74a574e7e5d06f55bd6e1527e51509dcb8206f3";
    static final String TOKENIZER = "https://raw.githubusercontent.com/spring-projects/spring-ai/refs/tags/v2.0.0/"
            + "models/spring-ai-transformers/src/main/resources/onnx/all-MiniLM-L6-v2/tokenizer.json";
    static final String TOKENIZER_SHA256 = "da0e79933b9ed51798a3ae27893d3c5fa4a201126cef75586296df9b4d2c62a0";

    @Test
    void searchingByMeaningTooAnswersMoreQuestionsWordedUnlikeTheGuide() throws Exception {
        Path cache = Path.of(System.getProperty("help.model.cache", "target/help-model"));
        HelpCatalog catalog = HelpFixtures.catalog();
        SemanticRetriever semantic = new SemanticRetriever(catalog,
                new OnnxEmbeddingSource(MODEL, SHA256, TOKENIZER, TOKENIZER_SHA256, cache), cache, Runnable::run);
        semantic.start();
        assertThat(semantic.state()).as(semantic.reason()).isEqualTo(SemanticRetriever.State.READY);

        HelpRetrievalTest.Results keyword = HelpRetrievalTest.run(new KeywordRetriever(catalog), "keyword");
        HelpRetrievalTest.Results meaning = HelpRetrievalTest.run(semantic, "semantic");
        HelpRetrievalTest.Results hybrid = HelpRetrievalTest.run(
                new HybridHelpRetriever(new KeywordRetriever(catalog), semantic), "hybrid");

        assertThat(hybrid.rate("plain")).as("plain questions").isGreaterThanOrEqualTo(0.9);
        assertThat(hybrid.rate("paraphrase")).as("paraphrased questions, hybrid against keyword")
                .isGreaterThan(keyword.rate("paraphrase"));
        assertThat(meaning.all).isNotEmpty();
        assertThat(hybrid.strongUncovered()).as("questions the guide does not answer, with a strong passage").isZero();
    }
}
