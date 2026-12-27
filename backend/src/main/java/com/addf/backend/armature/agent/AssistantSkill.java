package com.addf.backend.armature.agent;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Know how the assistant is given for the requests that need it (SPEC-INC-13, 13c; ADR-0035): the steps a person who
 * knows a service would take, as text. It adds no tool and no permission.
 *
 * @param source who wrote it, as people know it, such as a capability's display name
 * @param words a request with any of these words, whole and in any case, gets the skill
 * @param instructions the steps, in markdown
 */
@ValueObject
public record AssistantSkill(String name, String source, List<String> words, String instructions) {

    public AssistantSkill {
        words = List.copyOf(words);
    }

    /** How many of its words the request has. */
    long matches(Set<String> requestWords) {
        return words.stream().map(word -> word.toLowerCase(Locale.ROOT)).distinct().filter(requestWords::contains).count();
    }
}
