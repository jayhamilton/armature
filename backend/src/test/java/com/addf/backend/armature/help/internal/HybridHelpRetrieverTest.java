package com.addf.backend.armature.help.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.addf.backend.armature.help.HelpPassage;
import com.addf.backend.armature.help.HelpRetriever.Ranked;
import org.junit.jupiter.api.Test;

/** Merging the keyword and meaning lists by reciprocal rank fusion (SPEC-INC-18, 18b). */
class HybridHelpRetrieverTest {

    private static Ranked ranked(String slug, double score) {
        return new Ranked(new HelpPassage("tasks", slug, slug, List.of(), "", "", "text", "user"), score);
    }

    private static List<String> keys(List<Ranked> list) {
        return list.stream().map(r -> r.passage().slug()).toList();
    }

    @Test
    void aPassageBothListsLikeBeatsOneOnlyOneListLikes() {
        List<Ranked> words = List.of(ranked("a", 9), ranked("b", 8), ranked("c", 7));
        List<Ranked> meaning = List.of(ranked("d", 0.9), ranked("b", 0.8), ranked("e", 0.7));

        assertThat(keys(HybridHelpRetriever.fuse(words, meaning, 5))).containsExactly("b", "a", "d", "c", "e");
    }

    @Test
    void aPageNamedExactlyStaysFirstAndTheLimitHolds() {
        List<Ranked> words = List.of(ranked("exact", KeywordRetriever.EXACT), ranked("a", 9));
        List<Ranked> meaning = List.of(ranked("a", 0.9), ranked("b", 0.8));

        List<Ranked> fused = HybridHelpRetriever.fuse(words, meaning, 2);

        assertThat(keys(fused)).containsExactly("exact", "a");
        assertThat(fused.getFirst().score()).isGreaterThan(fused.get(1).score());
    }

    @Test
    void withNoModelTheKeywordListIsTheAnswer() {
        SemanticRetriever off = new SemanticRetriever(HelpFixtures.catalog(), null, java.nio.file.Path.of("target"),
                Runnable::run);
        KeywordRetriever keyword = HelpFixtures.keyword();
        HybridHelpRetriever hybrid = new HybridHelpRetriever(keyword, off);

        assertThat(hybrid.retrieve("How do I share a board?", 3))
                .isEqualTo(keyword.retrieve("How do I share a board?", 3));
        assertThat(off.state()).isEqualTo(SemanticRetriever.State.OFF);
    }
}
