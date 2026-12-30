package com.addf.backend.armature.help;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
