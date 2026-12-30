package com.addf.backend.armature.help;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.addf.backend.armature.help.internal.HelpPassages;
import org.springframework.stereotype.Service;

/**
 * Finds the help that answers a question (SPEC-INC-03, 03b: the assistant's {@code search_help}; SPEC-INC-18: by
 * passage). It asks a {@link HelpRetriever}: today keyword ranking (BM25); from 18b also ranking by meaning, merged.
 *
 * <p>Exact on purpose where it can be: a problem's type URI or code, a Settings tab, or a gadget type named in the
 * question finds its page first, because an answer that cites the wrong page is worse than none.
 */
@Service
public class HelpSearch {

    /** A link to a help section, as the assistant writes it: {@code /help/<section>/<slug>} with an optional anchor. */
    public static final Pattern LINK = Pattern.compile("/help/([a-z0-9]+(?:-[a-z0-9]+)*)/([a-z0-9]+(?:-[a-z0-9]+)*)"
            + "(?:#([a-z0-9_-]+))?");

    private final HelpRetriever retriever;
    private final HelpCatalog catalog;

    public HelpSearch(HelpRetriever retriever, HelpCatalog catalog) {
        this.retriever = retriever;
        this.catalog = catalog;
    }

    /** The passages that best answer the question, best first; empty when nothing matches. */
    public List<HelpRetriever.Ranked> passages(String question, int limit) {
        return retriever.retrieve(question == null ? "" : question, limit);
    }

    /**
     * The passages the search is confident answer the question, best first, at most {@code limit} (SPEC-INC-18, 18c):
     * named exactly, agreed on by both searches, or, with keywords only, with most of the question's words. Pages a
     * capability contributes are left out, since this help goes into the assistant's own instructions; the assistant
     * still finds them with {@code search_help}, as information.
     */
    public List<HelpPassage> strong(String question, int limit) {
        return passages(question, limit * 4).stream()
                .filter(HelpRetriever.Ranked::strong)
                .map(HelpRetriever.Ranked::passage)
                .filter(passage -> !HelpPageProvider.SECTION.equals(passage.section()))
                .limit(limit)
                .toList();
    }

    /** Every passage of one page, in order: what a problem's whole page gives the assistant. */
    public List<HelpPassage> page(String section, String slug) {
        return catalog.page(section, slug).map(HelpPassages::of).orElse(List.of());
    }

    /**
     * Where the guides site publishes a passage, relative to the site, such as {@code tasks/share-a-board#steps} or
     * {@code developer/extend/write-a-capability}; empty for a capability's page, which only this deployment serves.
     */
    public Optional<String> sitePath(HelpPassage passage) {
        if (HelpPageProvider.SECTION.equals(passage.section())) {
            return Optional.empty();
        }
        String path = HelpPassage.DEVELOPER_GUIDE.equals(passage.guide())
                ? catalog.page(passage.section(), passage.slug()).map(page -> page.frontMatter().get("path")).orElse(null)
                : passage.page();
        return Optional.ofNullable(path).map(page -> passage.anchor().isEmpty() ? page : page + "#" + passage.anchor());
    }

    /** The passage a help link names, if the catalog has it; a link with no anchor names the page's opening. */
    public Optional<HelpPassage> passage(String href) {
        Matcher link = LINK.matcher(href == null ? "" : href);
        if (!link.matches()) {
            return Optional.empty();
        }
        List<HelpPassage> passages = page(link.group(1), link.group(2));
        String anchor = link.group(3) == null ? "" : link.group(3);
        return passages.stream().filter(passage -> passage.anchor().equals(anchor)).findFirst()
                .or(() -> anchor.isEmpty() ? passages.stream().findFirst() : Optional.empty());
    }

    /** The pages of the best matching passages, best first, each once; empty when nothing matches. */
    public List<HelpPage> search(String question, int limit) {
        Map<String, HelpPassage> pages = new LinkedHashMap<>();
        for (HelpRetriever.Ranked ranked : passages(question, limit * 4)) {
            pages.putIfAbsent(ranked.passage().page(), ranked.passage());
            if (pages.size() == limit) {
                break;
            }
        }
        List<HelpPage> found = new ArrayList<>();
        pages.values().forEach(passage -> catalog.page(passage.section(), passage.slug()).ifPresent(found::add));
        return found;
    }
}
