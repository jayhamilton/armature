package com.addf.backend.armature.board;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.identity.ProtectedResource;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * The HAL {@code _links} of boards and gadget instances: which of the board's affordances this actor
 * may use now (SPEC-INC-02, scope 3).
 *
 * <h2>Pattern</h2>
 * Builder: each candidate link is offered with the rule that decides it, and the links that pass make
 * up the {@code _links} object.
 *
 * <h2>Principle</h2>
 * Single responsibility: the only place that decides which links appear. A link is present only when
 * the board's lifecycle allows the action and {@link AccessPolicy} permits the actor (ADR-0004), the
 * same two questions the service asks before it acts, so links and enforcement cannot disagree.
 *
 * <h2>Why here</h2>
 * The hosts show lock, publish, remove, and configure from these links (INC-02c), never from role
 * checks, so removing a rule here removes the control in every host.
 *
 * <h2>How to extend</h2>
 * A new board action is one more {@link #offer} with its rule, a page in {@code docs/help/relations/},
 * and a row in {@code docs/api/link-relations.md}. A new lifecycle event needs nothing here.
 *
 * <h2>See also</h2>
 * {@code docs/api/link-relations.md}, {@code BoardLinksApiTest}, ADR-0028.
 */
@Component
@DesignPattern(pattern = Pattern.BUILDER, role = "Builder", doc = "docs/patterns/builder.md")
@SolidPrinciple(value = Principle.SINGLE_RESPONSIBILITY, note = "The one place that decides which links appear.")
public class BoardLinks {

    /** Points every {@code arm:} relation at its page in the user guide (ADR-0004). */
    public static final Map<String, Object> CURIE = Map.of("name", "arm",
            "href", "https://jayhamilton.github.io/armature/relations/{rel}", "templated", true);

    private final AccessPolicy access;

    public BoardLinks(AccessPolicy access) {
        this.access = access;
    }

    /** A board's links for this actor: {@code self}, the CURIE, and every affordance that passes. */
    public Map<String, Object> board(Actor actor, Board board) {
        String href = BoardRepresentations.boardHref(board.id());
        Map<String, Object> links = start(href);
        ProtectedResource resource = BoardScopedResources.protectedResource(board);
        offer(links, "arm:configure", href, "Change this board", board.state().editable()
                && access.permits(actor, Permission.BOARD_EDIT, resource));
        offer(links, "arm:remove", href, "Remove this board", access.permits(actor, Permission.BOARD_ARCHIVE, resource));
        offer(links, "arm:share", "/roleAssignment", "Share this board", access.permits(actor, Permission.BOARD_SHARE, resource));
        transitions(actor, board).forEach((relation, link) -> links.put(relation, link));
        return links;
    }

    /**
     * A gadget instance's links: it can be configured or removed when its board can be changed, and its
     * data read when it has a data source.
     */
    public Map<String, Object> gadget(Actor actor, Board board, GadgetInstance gadget) {
        String href = BoardRepresentations.gadgetHref(gadget.id());
        Map<String, Object> links = start(href);
        boolean changeable = board.state().editable()
                && access.permits(actor, Permission.BOARD_EDIT, BoardScopedResources.protectedResource(board));
        offer(links, "arm:configure", href, "Change this gadget", changeable);
        offer(links, "arm:remove", href, "Remove this gadget", changeable);
        // Reading the data needs only what reading the gadget needs; the data source module serves it (INC-04a).
        offer(links, "arm:data", href + "/data", "Read this gadget's data", gadget.properties().get("dataSource") instanceof Map<?, ?>);
        return links;
    }

    /**
     * The lifecycle transitions this actor may fire on the board now, by relation: the events the state
     * accepts, filtered by each event's permission. Problems offer them as remediation too.
     */
    public Map<String, Object> transitions(Actor actor, Board board) {
        ProtectedResource resource = BoardScopedResources.protectedResource(board);
        Map<String, Object> links = new LinkedHashMap<>();
        for (BoardEvent event : BoardEvent.values()) {
            if (board.state().allowedEvents().contains(event) && access.permits(actor, event.permission(), resource)) {
                links.put(event.relation(), link(BoardRepresentations.boardHref(board.id()) + "/" + event.pathName(),
                        TITLES.get(event)));
            }
        }
        return links;
    }

    private static final Map<BoardEvent, String> TITLES = Map.of(BoardEvent.PUBLISH, "Publish this board",
            BoardEvent.DISCARD, "Discard this draft", BoardEvent.LOCK, "Lock this board", BoardEvent.UNLOCK,
            "Unlock this board", BoardEvent.ARCHIVE, "Archive this board");

    private static Map<String, Object> start(String self) {
        Map<String, Object> links = new LinkedHashMap<>();
        links.put("self", Map.of("href", self));
        links.put("curies", List.of(CURIE));
        return links;
    }

    private static void offer(Map<String, Object> links, String relation, String href, String title, boolean allowed) {
        if (allowed) {
            links.put(relation, link(href, title));
        }
    }

    private static Map<String, Object> link(String href, String title) {
        return Map.of("href", href, "title", title);
    }
}
