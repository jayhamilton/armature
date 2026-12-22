package com.addf.backend.armature.answer;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.JsonNode;

/** How answers look on the wire (TMF 630: {@code id}, {@code href}, {@code @type}). */
public final class AnswerRepresentations {

    public static final Set<String> ATTRIBUTES = Set.of("id", "href", "@type", "question", "gadget", "value",
            "answeredAt", "_links");

    private AnswerRepresentations() {
    }

    public record AnswerResource(String id, String href, @JsonProperty("@type") String type, String question,
            AnswerGadget gadget, JsonNode value, Instant answeredAt, @JsonProperty("_links") Map<String, Object> links) {
    }

    public static AnswerResource resource(Answer answer, Map<String, Object> links) {
        return new AnswerResource(answer.id(), href(answer.id()), "Answer", answer.question(), answer.gadget(),
                answer.value(), answer.answeredAt(), links);
    }

    public static String href(String answerId) {
        return "/answer/" + answerId;
    }
}
