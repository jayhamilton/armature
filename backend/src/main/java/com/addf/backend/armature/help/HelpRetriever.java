package com.addf.backend.armature.help;

import java.util.List;

import org.jmolecules.architecture.hexagonal.Port;

/**
 * One way of finding the help passages that answer a question (SPEC-INC-18). Keyword ranking is the first; ranking by
 * meaning, with an embedding model, is the second (18b), and {@link HelpSearch} merges what they find.
 */
@Port
public interface HelpRetriever {

    /** The passages that best answer {@code question}, best first, each with its score; empty when nothing matches. */
    List<Ranked> retrieve(String question, int limit);

    /**
     * One passage as a retriever ranked it. The score means something only within one retriever's list.
     *
     * @param strong whether the retriever is confident the passage answers the question (SPEC-INC-18, 18c): it was
     *        named exactly, both searches put it near the top, or, with keywords only, it has most of the question's
     *        words and a high score. Only a strong passage is put in the assistant's prompt before it is asked.
     */
    record Ranked(HelpPassage passage, double score, boolean strong) {

        public Ranked(HelpPassage passage, double score) {
            this(passage, score, false);
        }
    }
}
