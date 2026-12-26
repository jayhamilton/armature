package com.addf.backend.armature.a2a;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardLinks;
import com.addf.backend.armature.board.BoardProposal;
import com.addf.backend.armature.board.BoardRepresentations;
import com.addf.backend.armature.board.BoardRow;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.identity.Actor;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * A board as an artifact's data: the same JSON the REST API answers (TMF 630 attributes), with the board's gadget
 * instances in it, and each {@code href} and link made absolute. A peer gets in one artifact what a host gets in a
 * board read and one read per gadget.
 */
@Component
class BoardArtifacts {

    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {
    };

    private final BoardRepresentations representations;
    private final BoardLinks links;
    private final A2aLinks a2aLinks;
    private final JsonMapper json;

    BoardArtifacts(BoardRepresentations representations, BoardLinks links, A2aLinks a2aLinks, JsonMapper json) {
        this.representations = representations;
        this.links = links;
        this.a2aLinks = a2aLinks;
        this.json = json;
    }

    /** The board as {@code actor} may see it: its links are the ones the actor may follow. */
    Map<String, Object> board(Actor actor, Board board) {
        Map<String, Object> data = absolute(json.convertValue(
                representations.board(board).withLinks(links.board(actor, board)), MAP));
        List<Map<String, Object>> gadgets = new ArrayList<>();
        for (BoardRow row : board.rows()) {
            for (int column = 0; column < row.layout().columnCount(); column++) {
                for (GadgetInstance gadget : board.column(row.id(), column)) {
                    gadgets.add(absolute(json.convertValue(representations
                            .gadget(new BoardService.PlacedGadget(board, gadget))
                            .withLinks(links.gadget(actor, board, gadget)), MAP)));
                }
            }
        }
        data.put("gadgetInstance", gadgets);
        return data;
    }

    /** A board not made yet: the proposal's title, description, rows, and gadgets with their properties. */
    Map<String, Object> proposed(BoardProposal proposal) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("@type", "BoardProposal");
        data.putAll(json.convertValue(proposal, MAP));
        return data;
    }

    /** Replaces {@code href} with an absolute one, and {@code _links} with {@code links}: relation to href. */
    @SuppressWarnings("unchecked")
    private Map<String, Object> absolute(Map<String, Object> resource) {
        Map<String, Object> data = new LinkedHashMap<>(resource);
        if (data.get("href") instanceof String href) {
            data.put("href", a2aLinks.absolute(href));
        }
        if (data.remove("_links") instanceof Map<?, ?> hal) {
            data.put("links", a2aLinks.hrefs((Map<String, Object>) hal));
        }
        return data;
    }
}
