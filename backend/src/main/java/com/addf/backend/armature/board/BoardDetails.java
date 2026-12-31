package com.addf.backend.armature.board;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * The parts of a board its owner describes and may change at any time: what the board is called,
 * says, and looks like. Everything else about a board is decided by the server.
 *
 * @param contentWidth the side padding preset: {@code full}, {@code normal}, or {@code narrow}
 * @param illustration the picture beside the board's heading (SPEC-INC-21, 21d): one of the built in illustrations
 *        every host serves, {@code none} for no picture, or absent for the one the host picks for the board
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BoardDetails(String title, String description, String icon, String contentWidth, String illustration) {

    static final Set<String> CONTENT_WIDTHS = Set.of("full", "normal", "narrow");

    /** The built in illustrations (the hosts' {@code assets/images/illustrations}), and {@code none}. */
    static final Set<String> ILLUSTRATIONS = Set.of("none", "empty-state", "no-data", "in-progress", "celebration", "team",
            "collaboration", "server-down", "analytics", "notifications", "search", "settings", "security");

    /** The details of a board that leaves its illustration to the host. */
    public BoardDetails(String title, String description, String icon, String contentWidth) {
        this(title, description, icon, contentWidth, null);
    }

    /** Jackson reads a board's details through all of them. */
    @JsonCreator
    public BoardDetails {
    }

    /** @throws InvalidRequestException naming every rule broken */
    BoardDetails validated() {
        List<FieldProblem> problems = new ArrayList<>();
        if (title == null || title.isBlank()) {
            problems.add(new FieldProblem("/title", "a board needs a title."));
        }
        if (contentWidth != null && !CONTENT_WIDTHS.contains(contentWidth)) {
            problems.add(new FieldProblem("/contentWidth", "must be full, normal, or narrow."));
        }
        if (illustration != null && !ILLUSTRATIONS.contains(illustration)) {
            problems.add(new FieldProblem("/illustration", "must be none or one of the built in illustrations."));
        }
        if (!problems.isEmpty()) {
            throw new InvalidRequestException(problems);
        }
        return this;
    }
}
