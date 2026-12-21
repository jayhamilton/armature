package com.addf.backend.armature.board;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.stereotype.Component;

/**
 * The HAL {@code _links} of a board composition (SPEC-INC-03, scope 7): {@code arm:apply},
 * {@code arm:reject}, and {@code arm:undo} only when the composition's state accepts them and the actor
 * may change the board, and {@code arm:board} while the board exists.
 *
 * <h2>Pattern</h2>
 * Builder, as {@link BoardLinks}.
 *
 * <h2>Principle</h2>
 * Single responsibility: the one place that decides a composition's links, asking the lifecycle and
 * {@link AccessPolicy} the same questions {@link BoardCompositionService} asks before it acts.
 *
 * <h2>Why here</h2>
 * The assistant panel (03d) shows Apply, Reject, and Undo from these links alone, and the agent learns
 * from them what it may do next.
 *
 * <h2>How to extend</h2>
 * A new composition transition needs nothing here: its {@link CompositionEvent} is offered by name.
 *
 * <h2>See also</h2>
 * {@code docs/api/link-relations.md}, {@code BoardCompositionApiTest}.
 */
@Component
@DesignPattern(pattern = Pattern.BUILDER, role = "Builder", doc = "docs/patterns/builder.md")
@SolidPrinciple(value = Principle.SINGLE_RESPONSIBILITY, note = "The one place that decides a composition's links.")
public class BoardCompositionLinks {

    private final AccessPolicy access;
    private final BoardRepository boards;

    public BoardCompositionLinks(AccessPolicy access, BoardRepository boards) {
        this.access = access;
        this.boards = boards;
    }

    public Map<String, Object> composition(Actor actor, BoardComposition composition) {
        Map<String, Object> links = new LinkedHashMap<>();
        String href = BoardCompositionRepresentations.href(composition.id());
        links.put("self", Map.of("href", href));
        links.put("curies", List.of(BoardLinks.CURIE));
        Optional<Board> board = boards.findById(composition.boardId())
                .filter(found -> access.permits(actor, Permission.BOARD_READ, BoardScopedResources.protectedResource(found)));
        board.ifPresent(found -> links.put("arm:board", link(BoardRepresentations.boardHref(found.id()), "The board")));
        for (CompositionEvent event : CompositionEvent.values()) {
            if (composition.state().allowedEvents().contains(event) && permitted(actor, composition, board, event)) {
                links.put(event.relation(), link(href + "/" + event.pathName(), event.title()));
            }
        }
        return links;
    }

    /**
     * Whether the actor may take this transition on the board: an existing board needs {@code board:edit};
     * undoing a new board removes it, so needs {@code board:archive}; a new board not yet made is the
     * author's to apply or reject.
     */
    private boolean permitted(Actor actor, BoardComposition composition, Optional<Board> board, CompositionEvent event) {
        if (board.isEmpty()) {
            return composition.newBoard() && event != CompositionEvent.UNDO;
        }
        Permission needed = composition.newBoard() && event == CompositionEvent.UNDO
                ? Permission.BOARD_ARCHIVE : Permission.BOARD_EDIT;
        return access.permits(actor, needed, BoardScopedResources.protectedResource(board.get()));
    }

    private static Map<String, Object> link(String href, String title) {
        return Map.of("href", href, "title", title);
    }
}
