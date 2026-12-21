package com.addf.backend.armature.help;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

/**
 * Finds help pages by the words in a question (SPEC-INC-03, 03b: the assistant's {@code search_help}).
 * A page scores by how many of the question's words appear in it, its title and slug counting three times
 * as much as its body; a problem's code or status number in the question finds its page directly.
 *
 * <p>Deliberately simple and exact: the catalog is small, every page is written by hand, and an answer
 * that cites the wrong page is worse than none. Ranking by meaning is a later choice, if the catalog grows.
 */
@Service
public class HelpSearch {

    private static final Set<String> IGNORED = Set.of("a", "an", "the", "is", "it", "i", "my", "me", "do", "does",
            "what", "why", "how", "can", "cant", "can't", "to", "of", "on", "in", "this", "that", "and", "or", "with",
            "for", "mean", "means", "error", "says", "say", "you", "your", "be", "are", "not");

    private final HelpCatalog catalog;

    public HelpSearch(HelpCatalog catalog) {
        this.catalog = catalog;
    }

    /** The best matching pages, best first; empty when nothing matches. */
    public List<HelpPage> search(String question, int limit) {
        Set<String> words = Arrays.stream(question.toLowerCase(Locale.ROOT).split("[^a-z0-9:-]+"))
                .filter(word -> word.length() > 1 && !IGNORED.contains(word))
                .collect(Collectors.toSet());
        if (words.isEmpty()) {
            return List.of();
        }
        return catalog.pages().stream()
                .map(page -> new Scored(page, score(page, words)))
                .filter(scored -> scored.score() > 0)
                .sorted(Comparator.comparingInt(Scored::score).reversed())
                .limit(limit)
                .map(Scored::page)
                .toList();
    }

    private static int score(HelpPage page, Set<String> words) {
        String heading = (page.slug().replace('-', ' ') + " " + page.frontMatter().getOrDefault("title", "") + " "
                + page.frontMatter().getOrDefault("status", "") + " " + page.frontMatter().getOrDefault("code", ""))
                .toLowerCase(Locale.ROOT);
        String body = page.body().toLowerCase(Locale.ROOT);
        int score = 0;
        for (String word : words) {
            score += (heading.contains(word) ? 3 : 0) + (body.contains(word) ? 1 : 0);
        }
        return score;
    }

    private record Scored(HelpPage page, int score) {
    }
}
