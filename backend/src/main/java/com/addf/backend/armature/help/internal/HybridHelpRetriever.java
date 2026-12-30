package com.addf.backend.armature.help.internal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.help.HelpPassage;
import com.addf.backend.armature.help.HelpRetriever;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * The help search as everyone uses it (SPEC-INC-18, 18b): keyword ranking and ranking by meaning, merged.
 *
 * <h2>Pattern</h2>
 * Composite: it answers {@link HelpRetriever}'s question by asking its parts and merging their lists, so
 * {@code HelpSearch} treats one retriever and two alike.
 *
 * <h2>Principle</h2>
 * Liskov substitution: with no embedding model it answers exactly as the keyword search alone would.
 *
 * <h2>Why here</h2>
 * Words find exact names (a Settings tab, an error code) that meaning blurs; meaning finds questions worded unlike the
 * guide that words miss. Neither alone is enough.
 *
 * <h2>How to extend</h2>
 * Another way of ranking is another list to fuse; the merge does not change.
 *
 * <h2>See also</h2>
 * {@link KeywordRetriever}, {@link SemanticRetriever}, {@code docs/patterns/composite.md}.
 *
 * <p>The lists are merged by <em>reciprocal rank fusion</em>: a passage scores {@code 1 / (60 + rank)} in each list
 * (rank 1 is the best), and its scores are added. It uses only each list's order, so a cosine similarity and a BM25
 * score never need to be put on one scale, and a passage both lists like rises above one that only one of them likes.
 * A page the question names exactly (see {@link KeywordRetriever}) stays first.
 *
 * <p>A passage is <em>strong</em> when it was named exactly, or when both lists put it in their top {@value #AGREE} and
 * one of them is sure of it on its own terms: the keyword search found most of the question's words in it, or its
 * meaning is close to the question's (a cosine similarity of {@value #CLOSE} or more). Two ways of reading the question
 * agreeing on a passage that neither is sure of is not enough (SPEC-INC-18, 18c).
 */
@Primary
@Component
@DesignPattern(pattern = Pattern.COMPOSITE, role = "Composite", doc = "docs/patterns/composite.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "With no embedding model it answers as keywords alone.")
public class HybridHelpRetriever implements HelpRetriever {

    /** The constant of reciprocal rank fusion; 60 is the value its authors found works across collections. */
    static final int K = 60;
    /** How far down each list the merge looks. */
    static final int DEPTH = 20;
    /** How near the top both lists must put a passage for it to be strong. */
    static final int AGREE = 3;
    /** A cosine similarity this high is sure on its own. */
    static final double CLOSE = 0.5;

    private final KeywordRetriever keyword;
    private final SemanticRetriever semantic;

    public HybridHelpRetriever(KeywordRetriever keyword, SemanticRetriever semantic) {
        this.keyword = keyword;
        this.semantic = semantic;
    }

    @Override
    public List<Ranked> retrieve(String question, int limit) {
        List<Ranked> words = keyword.retrieve(question, Math.max(limit, DEPTH));
        List<Ranked> meaning = semantic.retrieve(question, Math.max(limit, DEPTH));
        if (meaning.isEmpty()) {
            return words.size() > limit ? List.copyOf(words.subList(0, limit)) : words;
        }
        return fuse(words, meaning, limit);
    }

    static List<Ranked> fuse(List<Ranked> words, List<Ranked> meaning, int limit) {
        List<Ranked> fused = new ArrayList<>();
        Set<String> placed = new LinkedHashSet<>();
        for (Ranked ranked : words) {
            if (ranked.score() >= KeywordRetriever.EXACT && placed.add(ranked.passage().key())) {
                fused.add(new Ranked(ranked.passage(), 1.0 + (double) K / (K + fused.size() + 1), true));
            }
        }
        Map<String, Double> scores = new LinkedHashMap<>();
        Map<String, HelpPassage> passages = new LinkedHashMap<>();
        for (List<Ranked> list : List.of(words, meaning)) {
            for (int rank = 0; rank < list.size(); rank++) {
                HelpPassage passage = list.get(rank).passage();
                scores.merge(passage.key(), 1.0 / (K + rank + 1), Double::sum);
                passages.putIfAbsent(passage.key(), passage);
            }
        }
        Set<String> agreed = new LinkedHashSet<>(top(words));
        agreed.retainAll(top(meaning));
        Set<String> sure = new LinkedHashSet<>();
        words.stream().filter(Ranked::strong).forEach(ranked -> sure.add(ranked.passage().key()));
        meaning.stream().filter(ranked -> ranked.score() >= CLOSE).forEach(ranked -> sure.add(ranked.passage().key()));
        agreed.retainAll(sure);
        scores.entrySet().stream()
                .filter(entry -> !placed.contains(entry.getKey()))
                .sorted(Map.Entry.<String, Double>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .forEach(entry -> fused.add(new Ranked(passages.get(entry.getKey()), entry.getValue(),
                        agreed.contains(entry.getKey()))));
        return fused.size() > limit ? List.copyOf(fused.subList(0, limit)) : List.copyOf(fused);
    }

    private static List<String> top(List<Ranked> list) {
        return list.stream().limit(AGREE).map(ranked -> ranked.passage().key()).toList();
    }
}
