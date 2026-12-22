package com.addf.backend.armature.answer;

import java.time.Instant;
import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.board.BoardRepresentations;
import com.addf.backend.armature.board.BoardRepresentations.Ref;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.JsonNode;

/** How pinned answers look on the wire (TMF 630: {@code id}, {@code href}, {@code @type}). */
public final class PinnedAnswerRepresentations {

    public static final Set<String> ATTRIBUTES = Set.of("id", "href", "@type", "question", "state", "value",
            "refreshedAt", "failure", "answer", "board", "gadgetInstance", "version", "creationDate", "lastUpdate",
            "_links");

    private PinnedAnswerRepresentations() {
    }

    /** @param failure why the last refresh failed; left out unless {@code FAILED} */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PinnedAnswerResource(String id, String href, @JsonProperty("@type") String type, String question,
            String state, JsonNode value, Instant refreshedAt, RefreshFailure failure, Ref answer, Ref board,
            Ref gadgetInstance, long version, Instant creationDate, Instant lastUpdate,
            @JsonProperty("_links") Map<String, Object> links) {
    }

    /** {@code POST /answer/{id}/pin}: the board to pin to, or nothing for the default board. */
    public record PinRequest(Ref board) {
    }

    public static PinnedAnswerResource resource(PinnedAnswer pinned, Map<String, Object> links) {
        return new PinnedAnswerResource(pinned.id(), href(pinned.id()), "PinnedAnswer", pinned.question(),
                pinned.state().name(), pinned.value(), pinned.refreshedAt(), pinned.failure(),
                new Ref(pinned.answerId(), AnswerRepresentations.href(pinned.answerId()), "Answer"),
                new Ref(pinned.boardId(), BoardRepresentations.boardHref(pinned.boardId()), "Board"),
                new Ref(pinned.gadgetId(), BoardRepresentations.gadgetHref(pinned.gadgetId()), "GadgetInstance"),
                pinned.version(), pinned.creationDate(), pinned.lastUpdate(), links);
    }

    public static String href(String pinnedAnswerId) {
        return "/pinnedAnswer/" + pinnedAnswerId;
    }
}
