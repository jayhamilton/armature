package com.addf.backend.armature.board;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.addf.backend.armature.board.BoardRepresentations.Ref;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/** How board compositions look on the wire (TMF 630: {@code id}, {@code href}, {@code @type}). */
public final class BoardCompositionRepresentations {

    public static final Set<String> ATTRIBUTES = Set.of("id", "href", "@type", "state", "board", "newBoard",
            "baseVersion", "appliedVersion", "proposal", "changes", "version", "creationDate", "lastUpdate", "_links");

    private BoardCompositionRepresentations() {
    }

    /**
     * @param appliedVersion the board's version the apply made; left out until applied
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record BoardCompositionResource(String id, String href, @JsonProperty("@type") String type, String state,
            Ref board, boolean newBoard, long baseVersion, Long appliedVersion, BoardProposal proposal,
            List<BoardChange> changes, long version, Instant creationDate, Instant lastUpdate,
            @JsonProperty("_links") Map<String, Object> links) {
    }

    /**
     * {@code POST /boardComposition}: the board to reshape ({@code null} for a new board) and the whole
     * board proposed.
     */
    public record CompositionCreate(Ref board, BoardProposal proposal) {
    }

    public static BoardCompositionResource resource(BoardComposition composition, Map<String, Object> links) {
        return new BoardCompositionResource(composition.id(), href(composition.id()), "BoardComposition",
                composition.state().name(), new Ref(composition.boardId(),
                        BoardRepresentations.boardHref(composition.boardId()), "Board"),
                composition.newBoard(), composition.baseVersion(),
                composition.appliedVersion() == 0 ? null : composition.appliedVersion(), composition.proposal(),
                composition.changes(), composition.version(), composition.creationDate(), composition.lastUpdate(),
                links);
    }

    public static String href(String compositionId) {
        return "/boardComposition/" + compositionId;
    }
}
