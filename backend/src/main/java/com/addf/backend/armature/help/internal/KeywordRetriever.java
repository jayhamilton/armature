package com.addf.backend.armature.help.internal;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.addf.backend.armature.help.HelpCatalog;
import com.addf.backend.armature.help.HelpPage;
import com.addf.backend.armature.help.HelpPassage;
import com.addf.backend.armature.help.HelpRetriever;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Finds help passages by their words, ranked with BM25 (SPEC-INC-18, 18a).
 *
 * <p>BM25 is the standard keyword ranking. For each word of the question that a passage has, it adds the word's
 * <em>rarity</em> (a word in few passages tells more than one in many) times its <em>weight in the passage</em>, which
 * grows with how often the word appears but less and less ({@link #K1}), and is lowered for passages longer than most
 * ({@link #B}). Here a word counts three times in the page's title, twice in a heading or the page's description, and
 * once in the text. Words are compared after {@link EnglishStemmer} and the guide's synonyms
 * ({@code docs/help/synonyms.json}). Passages from the developer guide and from the link relation reference count half,
 * so a question about using Armature is answered from the pages written for people who use it first.
 *
 * <p>Some questions name a page exactly: a problem's {@code type} URI or {@code code}, a Settings tab ("the Endpoints
 * tab"), or a gadget type ("the Bar Chart gadget"). That page's opening comes first, whatever the ranking says.
 *
 * <p>The index is built on first use and again whenever the catalog's pages change, as they do when a capability is
 * activated.
 */
@SecondaryAdapter
@Component
public class KeywordRetriever implements HelpRetriever {

    static final double K1 = 1.2;
    static final double B = 0.75;
    static final double TITLE = 3;
    static final double HEADING = 2;
    static final double DESCRIPTION = 2;
    static final double TEXT = 1;
    /** How much a passage from the developer guide or the link relation reference counts. */
    static final double LESS = 0.5;
    /** The link relation pages: a reference for clients following links, below the pages written for people. */
    static final String REFERENCE = "relations";
    /** The score an exact name gets, above any ranking. */
    static final double EXACT = 1_000;
    /** With keywords only, a passage is a strong answer from this score... */
    static final double STRONG_SCORE = 6.0;
    /** ...when it also has at least this share of the question's words (SPEC-INC-18, 18c; docs/agent/help-retrieval.md). */
    static final double STRONG_COVERAGE = 0.6;

    private static final Pattern WORDS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern PROBLEM_TYPE = Pattern.compile("problems/([a-z0-9]+(?:-[a-z0-9]+)*)");
    private static final Pattern PROBLEM_CODE = Pattern.compile("\\bARM(?:-[A-Z0-9]+)+\\b", Pattern.CASE_INSENSITIVE);
    private static final Set<String> IGNORED = Set.of("a", "an", "the", "is", "it", "i", "my", "me", "do", "does",
            "what", "why", "how", "can", "cant", "to", "of", "on", "in", "this", "that", "and", "or", "with", "for",
            "mean", "means", "says", "say", "you", "your", "be", "are", "not", "there", "where", "when", "which", "who",
            "if", "at", "as", "by", "from", "so", "we", "our", "am", "was", "were", "will", "would", "should", "could",
            "get", "got", "want", "need", "s", "t", "don", "doesn", "isn", "about", "any", "some", "into", "its");

    private final HelpCatalog catalog;
    private final Map<String, String> synonyms;
    private volatile Index index;

    public KeywordRetriever(HelpCatalog catalog) {
        this.catalog = catalog;
        this.synonyms = readSynonyms();
    }

    @Override
    public List<Ranked> retrieve(String question, int limit) {
        if (question == null || question.isBlank() || limit <= 0) {
            return List.of();
        }
        Index current = index();
        List<Ranked> ranked = new ArrayList<>();
        Set<String> placed = new LinkedHashSet<>();
        for (HelpPassage exact : current.exact(question)) {
            if (placed.add(exact.key())) {
                ranked.add(new Ranked(exact, EXACT, true));
            }
        }
        List<String> terms = terms(question);
        if (!terms.isEmpty()) {
            current.rank(terms).stream()
                    .filter(scored -> placed.add(scored.passage().key()))
                    .forEach(ranked::add);
        }
        return ranked.size() > limit ? List.copyOf(ranked.subList(0, limit)) : List.copyOf(ranked);
    }

    /** The question's words as the index compares them. */
    List<String> terms(String text) {
        List<String> terms = new ArrayList<>();
        for (String word : WORDS.split(text.toLowerCase(Locale.ROOT))) {
            if (word.isEmpty() || IGNORED.contains(word) || (word.length() < 2 && !Character.isDigit(word.charAt(0)))) {
                continue;
            }
            String canonical = synonyms.getOrDefault(word, word);
            String stem = EnglishStemmer.stem(canonical);
            terms.add(synonyms.getOrDefault(stem, stem));
        }
        return terms;
    }

    private Index index() {
        List<HelpPage> pages = catalog.pages();
        long fingerprint = fingerprint(pages);
        Index current = index;
        if (current == null || current.fingerprint() != fingerprint) {
            current = new Index(fingerprint, pages);
            index = current;
        }
        return current;
    }

    private static long fingerprint(List<HelpPage> pages) {
        long hash = pages.size();
        for (HelpPage page : pages) {
            hash = 31 * hash + page.section().hashCode();
            hash = 31 * hash + page.slug().hashCode();
            hash = 31 * hash + page.markdown().hashCode();
        }
        return hash;
    }

    /** Each word of a group maps to the group's first word, before and after stemming. */
    private static Map<String, String> readSynonyms() {
        ClassPathResource resource = new ClassPathResource("help/synonyms.json");
        Map<String, String> map = new HashMap<>();
        if (!resource.exists()) {
            return map;
        }
        try (InputStream in = resource.getInputStream()) {
            JsonNode root = JsonMapper.shared().readTree(in);
            for (JsonNode group : root.path("groups")) {
                String first = group.get(0).asString();
                for (JsonNode word : group) {
                    map.put(word.asString(), first);
                    map.put(EnglishStemmer.stem(word.asString()), EnglishStemmer.stem(first));
                }
            }
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        return map;
    }

    /** The passages of one version of the catalog, with what BM25 needs to rank them. */
    private final class Index {

        private final long fingerprint;
        private final List<Doc> docs = new ArrayList<>();
        private final Map<String, Integer> documentFrequency = new HashMap<>();
        private final Map<String, HelpPassage> openings = new HashMap<>();
        private final Map<String, String> codes = new HashMap<>();
        private final Map<String, String> names = new HashMap<>();
        private final double averageLength;

        Index(long fingerprint, List<HelpPage> pages) {
            this.fingerprint = fingerprint;
            double total = 0;
            for (HelpPage page : pages) {
                List<HelpPassage> passages = HelpPassages.of(page);
                if (passages.isEmpty()) {
                    continue;
                }
                HelpPassage opening = passages.getFirst();
                openings.put(page.section() + "/" + page.slug(), opening);
                Optional.ofNullable(page.frontMatter().get("code"))
                        .ifPresent(code -> codes.put(code.toUpperCase(Locale.ROOT), opening.page()));
                if ("settings".equals(page.section()) || "gadgets".equals(page.section())) {
                    String name = opening.title().toLowerCase(Locale.ROOT);
                    names.put("settings".equals(page.section()) ? name : name + " gadget", opening.page());
                }
                String problem = String.join(" ", page.frontMatter().getOrDefault("code", ""),
                        page.frontMatter().getOrDefault("status", ""));
                for (HelpPassage passage : passages) {
                    Map<String, Double> weights = new HashMap<>();
                    add(weights, terms(passage.title() + " " + problem), TITLE);
                    add(weights, terms(String.join(" ", passage.headings())), HEADING);
                    add(weights, terms(passage.description()), DESCRIPTION);
                    add(weights, terms(passage.text()), TEXT);
                    double length = weights.values().stream().mapToDouble(Double::doubleValue).sum();
                    total += length;
                    weights.keySet().forEach(term -> documentFrequency.merge(term, 1, Integer::sum));
                    docs.add(new Doc(passage, weights, length));
                }
            }
            averageLength = docs.isEmpty() ? 1 : total / docs.size();
        }

        long fingerprint() {
            return fingerprint;
        }

        private static void add(Map<String, Double> weights, List<String> terms, double weight) {
            for (String term : terms) {
                weights.merge(term, weight, Double::sum);
            }
        }

        /** Pages the question names exactly, in the order it names them. */
        List<HelpPassage> exact(String question) {
            List<HelpPassage> found = new ArrayList<>();
            Matcher type = PROBLEM_TYPE.matcher(question);
            while (type.find()) {
                Optional.ofNullable(openings.get("problems/" + type.group(1))).ifPresent(found::add);
            }
            Matcher code = PROBLEM_CODE.matcher(question);
            while (code.find()) {
                Optional.ofNullable(codes.get(code.group().toUpperCase(Locale.ROOT))).map(openings::get)
                        .ifPresent(found::add);
            }
            String lower = question.toLowerCase(Locale.ROOT);
            names.entrySet().stream()
                    .filter(name -> lower.contains(name.getKey()))
                    .sorted(Comparator.comparingInt(name -> lower.indexOf(name.getKey())))
                    .forEach(name -> found.add(openings.get(name.getValue())));
            return found;
        }

        List<Ranked> rank(List<String> terms) {
            Set<String> unique = new LinkedHashSet<>(terms);
            List<Ranked> ranked = new ArrayList<>();
            for (Doc doc : docs) {
                double score = 0;
                int matched = 0;
                for (String term : unique) {
                    Double frequency = doc.weights().get(term);
                    if (frequency == null) {
                        continue;
                    }
                    matched++;
                    int df = documentFrequency.get(term);
                    double idf = Math.log(1 + (docs.size() - df + 0.5) / (df + 0.5));
                    score += idf * frequency * (K1 + 1)
                            / (frequency + K1 * (1 - B + B * doc.length() / averageLength));
                }
                if (score > 0) {
                    if (HelpPassage.DEVELOPER_GUIDE.equals(doc.passage().guide())
                            || REFERENCE.equals(doc.passage().section())) {
                        score *= LESS;
                    }
                    double coverage = (double) matched / unique.size();
                    ranked.add(new Ranked(doc.passage(), score,
                            score >= STRONG_SCORE && coverage >= STRONG_COVERAGE));
                }
            }
            ranked.sort(Comparator.comparingDouble(Ranked::score).reversed()
                    .thenComparing(scored -> scored.passage().key()));
            return ranked;
        }
    }

    private record Doc(HelpPassage passage, Map<String, Double> weights, double length) {
    }
}
