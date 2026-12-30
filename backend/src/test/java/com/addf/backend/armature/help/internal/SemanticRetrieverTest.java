package com.addf.backend.armature.help.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import com.addf.backend.armature.help.HelpCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Ranking by meaning, with a stand in for the model (SPEC-INC-18, 18b): its "embedding" counts letters, so texts
 * sharing letters point the same way. Enough to check the index, the cache, and what happens when the model fails.
 */
class SemanticRetrieverTest {

    @TempDir
    Path cache;

    private final HelpCatalog catalog = HelpFixtures.catalog();

    /** Counts how many texts it was asked to embed, and can be told to fail. */
    static final class LetterCounts implements EmbeddingSource {

        final AtomicInteger embedded = new AtomicInteger();
        final String name;
        volatile boolean fail;

        LetterCounts(String name) {
            this.name = name;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public Embedder open() {
            return texts -> {
                if (fail) {
                    throw new IllegalStateException("model gone");
                }
                List<float[]> vectors = new ArrayList<>();
                for (String text : texts) {
                    embedded.incrementAndGet();
                    float[] counts = new float[26];
                    for (char letter : text.toLowerCase(Locale.ROOT).toCharArray()) {
                        if (letter >= 'a' && letter <= 'z') {
                            counts[letter - 'a']++;
                        }
                    }
                    vectors.add(counts);
                }
                return vectors;
            };
        }
    }

    @Test
    void oncePassagesAreEmbeddedAQuestionFindsTheNearest() {
        LetterCounts model = new LetterCounts("letters");
        SemanticRetriever semantic = new SemanticRetriever(catalog, model, cache, Runnable::run);
        assertThat(semantic.retrieve("share a board", 3)).as("before it starts").isEmpty();

        semantic.start();

        assertThat(semantic.state()).isEqualTo(SemanticRetriever.State.READY);
        assertThat(semantic.passages()).isGreaterThan(300);
        assertThat(semantic.retrieve("share a board", 3)).hasSize(3)
                .allMatch(ranked -> ranked.score() >= SemanticRetriever.MIN_SIMILARITY);
    }

    @Test
    void aRestartEmbedsNothingAgainButAnotherModelDoes() throws Exception {
        LetterCounts first = new LetterCounts("letters");
        new SemanticRetriever(catalog, first, cache, Runnable::run).start();
        assertThat(first.embedded.get()).isGreaterThan(300);
        assertThat(Files.exists(cache.resolve("help-vectors-letters.bin"))).isTrue();

        LetterCounts again = new LetterCounts("letters");
        SemanticRetriever restarted = new SemanticRetriever(catalog, again, cache, Runnable::run);
        restarted.start();
        assertThat(again.embedded.get()).as("texts embedded after a restart").isZero();
        assertThat(restarted.state()).isEqualTo(SemanticRetriever.State.READY);

        LetterCounts other = new LetterCounts("other-model");
        new SemanticRetriever(catalog, other, cache, Runnable::run).start();
        assertThat(other.embedded.get()).as("another model never reads these vectors").isGreaterThan(300);
    }

    @Test
    void aModelThatFailsLeavesTheKeywordsToAnswerAndSaysWhy() {
        LetterCounts model = new LetterCounts("letters");
        SemanticRetriever semantic = new SemanticRetriever(catalog, model, cache, Runnable::run);
        semantic.start();
        model.fail = true;

        assertThat(semantic.retrieve("share a board", 3)).isEmpty();
        assertThat(semantic.state()).isEqualTo(SemanticRetriever.State.FAILED);
        assertThat(semantic.reason()).contains("model gone");
        assertThat(new HelpSearchHealthIndicator(semantic).health().getDetails())
                .containsEntry("search", "keyword only").containsKey("reason");
    }

    @Test
    void aModelThatCannotOpenIsReportedNotThrown() {
        EmbeddingSource broken = new EmbeddingSource() {
            @Override
            public String name() {
                return "broken";
            }

            @Override
            public Embedder open() throws Exception {
                throw new java.io.IOException("download blocked");
            }
        };
        SemanticRetriever semantic = new SemanticRetriever(catalog, broken, cache, Runnable::run);
        semantic.start();

        assertThat(semantic.state()).isEqualTo(SemanticRetriever.State.FAILED);
        assertThat(semantic.reason()).isEqualTo("download blocked");
        assertThat(semantic.retrieve("anything", 3)).isEmpty();
    }

    @Test
    void aFileWhoseChecksumIsWrongIsNeverUsed() throws Exception {
        Path file = cache.resolve("model.onnx");
        Files.writeString(file, "not a model");
        OnnxEmbeddingSource source = new OnnxEmbeddingSource(file.toUri().toString(), "00", file.toUri().toString(),
                "00", cache);

        org.assertj.core.api.Assertions.assertThatThrownBy(source::open).hasMessageContaining("SHA-256");
        assertThat(Files.exists(file)).as("a file of the person's own is never deleted").isTrue();
    }
}
