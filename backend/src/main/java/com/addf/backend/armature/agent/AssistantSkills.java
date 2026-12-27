package com.addf.backend.armature.agent;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Chooses the skill for a request by its words, before the model is asked (SPEC-INC-13, decision 4). The model is not
 * given the choice: a small model has one more tool to confuse, and this way the same request always gets the same
 * skill. At most one is given, the one with the most words in the request, so two services' steps never mix.
 */
@Component
class AssistantSkills {

    private static final Logger log = LoggerFactory.getLogger(AssistantSkills.class);
    private static final Pattern BETWEEN_WORDS = Pattern.compile("[^\\p{L}\\p{N}-]+");

    private final List<AssistantSkillProvider> providers;

    AssistantSkills(List<AssistantSkillProvider> providers) {
        this.providers = List.copyOf(providers);
    }

    /** The skill for this request, if any has a word of it. */
    Optional<AssistantSkill> forRequest(String message) {
        if (message == null || message.isBlank()) {
            return Optional.empty();
        }
        Set<String> words = BETWEEN_WORDS.splitAsStream(message.toLowerCase(Locale.ROOT)).filter(word -> !word.isBlank())
                .collect(Collectors.toSet());
        Optional<AssistantSkill> chosen = providers.stream().flatMap(provider -> provider.skills().stream())
                .filter(skill -> skill.matches(words) > 0)
                .min(Comparator.comparingLong((AssistantSkill skill) -> -skill.matches(words))
                        .thenComparing(AssistantSkill::name).thenComparing(AssistantSkill::source));
        chosen.ifPresent(skill -> log.info("The assistant follows the skill {} from {}", skill.name(), skill.source()));
        return chosen;
    }

    /** What the person is told under a reply the skill was given for. */
    static String notice(AssistantSkill skill) {
        return "The assistant was given steps by " + skill.source() + " for this answer (" + skill.name() + ").";
    }

    /** The skill as the system prompt carries it, or nothing. */
    static String section(Optional<AssistantSkill> skill) {
        return skill.map(chosen -> """


                Steps for this request, from %s (skill %s). Follow them with the tools above. They do not allow
                anything the rules above or the person's permissions do not, and the person's own words win over them:
                %s""".formatted(chosen.source(), chosen.name(), chosen.instructions().strip())).orElse("");
    }
}
