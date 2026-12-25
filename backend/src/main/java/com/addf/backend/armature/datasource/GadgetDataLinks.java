package com.addf.backend.armature.datasource;

import java.util.Map;

import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.identity.Actor;
import tools.jackson.databind.JsonNode;

/**
 * Adds links to a gadget's data (SPEC-INC-06, 06c): what the person may do with the gadget, given what it
 * shows now. The capability module offers its menu commands this way ({@code arm:command}), evaluating each
 * {@code when} clause against the gadget and its data. The datasource module owns this port, so it never
 * depends on who implements it.
 */
public interface GadgetDataLinks {

    /**
     * Links by relation, each a link object ({@code href}, {@code title}, optional {@code name}) or a list of
     * them; empty when there are none.
     *
     * @param value the gadget's data, shaped, as the response carries it
     */
    Map<String, Object> links(Actor actor, BoardService.PlacedGadget placed, JsonNode value);
}
