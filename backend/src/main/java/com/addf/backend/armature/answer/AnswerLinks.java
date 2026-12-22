package com.addf.backend.armature.answer;

import java.util.LinkedHashMap;
import java.util.Map;

import com.addf.backend.armature.identity.Actor;
import org.springframework.stereotype.Component;

/**
 * The HAL {@code _links} of an answer: {@code self} for now; {@code arm:pin} arrives with pinning
 * (SPEC-INC-05, 05b).
 */
@Component
public class AnswerLinks {

    public Map<String, Object> answer(Actor actor, Answer answer) {
        Map<String, Object> links = new LinkedHashMap<>();
        links.put("self", Map.of("href", AnswerRepresentations.href(answer.id())));
        return links;
    }
}
