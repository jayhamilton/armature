package com.addf.backend.armature.board;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.identity.ProtectedResourceRemoved;
import com.addf.backend.armature.identity.Scope;
import com.addf.backend.armature.lifecycle.TransitionNotAllowedException;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ResourceNotFoundException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The only way boards change. Controllers (and, from INC-03, the agent's tools) translate their
 * protocol into these calls; every rule about what a change may do lives in {@link Board}.
 *
 * <p>Every call names the {@link Actor} it is made for, and {@link AccessPolicy} decides what that
 * actor may do (INC-01c2). Each single board call declares the permission it needs with
 * {@code @PreAuthorize}; a board the actor may not read is not found, the same as one that does not
 * exist, so its id gives nothing away (ADR-0022, ADR-0024). Lists hold only what the actor may read.
 */
@Service
public class BoardService {

    private final BoardRepository repository;
    private final BoardLifecycle lifecycle;
    private final AccessPolicy access;
    private final ApplicationEventPublisher events;
    private final BoardLinks links;
    private final Clock clock;

    @Autowired
    public BoardService(BoardRepository repository, BoardLifecycle lifecycle, AccessPolicy access,
            ApplicationEventPublisher events, BoardLinks links) {
        // Ticks in microseconds, the precision PostgreSQL keeps, so a board reads back exactly as saved.
        this(repository, lifecycle, access, events, links, Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000)));
    }

    BoardService(BoardRepository repository, BoardLifecycle lifecycle, AccessPolicy access,
            ApplicationEventPublisher events, BoardLinks links, Clock clock) {
        this.repository = repository;
        this.lifecycle = lifecycle;
        this.access = access;
        this.events = events;
        this.links = links;
        this.clock = clock;
    }

    /**
     * Fires a lifecycle event on a board (SPEC-INC-02, scope 1): the actor needs the event's permission,
     * the board must be at the version the caller expects, and the lifecycle decides whether its state
     * accepts the event. A refusal names the board and the transitions the actor may take instead.
     * A transition that succeeds publishes its {@link BoardLifecycleEvent} in the same transaction
     * (SPEC-INC-02, 02b); a refused one publishes nothing.
     */
    @PreAuthorize("hasPermission(#id, 'Board', #event.permission().code())")
    @Transactional
    public Board transition(Actor actor, String id, BoardEvent event, ExpectedVersion expected) {
        Board current = board(actor, id);
        expected.check(current);
        BoardState next;
        try {
            next = lifecycle.fire(current.state(), event);
        } catch (TransitionNotAllowedException refused) {
            throw new ProblemException(ProblemType.TRANSITION_NOT_ALLOWED, "A " + current.state().name()
                    + " board cannot " + event.pathName() + ".", List.of(), remedies(actor, current));
        }
        Board saved = repository.save(current.withState(next, clock.instant()));
        events.publishEvent(event.fact(UUID.randomUUID(), current, saved, actor.userId()));
        return saved;
    }

    /** The boards in the actor's organization that the actor may read, oldest first. */
    public List<Board> boards(Actor actor) {
        return repository.findAllInOrganization(actor.organizationId()).stream()
                .filter(board -> access.permits(actor, Permission.BOARD_READ,
                        BoardScopedResources.protectedResource(board)))
                .toList();
    }

    @PreAuthorize("hasPermission(#id, 'Board', 'board:read')")
    public Board board(Actor actor, String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("board", id));
    }

    /**
     * A new board starts in the lifecycle's initial state, with one row per layout given. It belongs
     * to the actor's organization, and the actor is its owner.
     */
    public Board create(Actor actor, BoardDetails details, List<RowLayout> rowLayouts) {
        return create(actor, null, details, rowLayouts.stream().map(layout -> new BoardRow(null, layout)).toList())
                .value();
    }

    /**
     * Creates a board with the id the client chose (a new one when {@code id} is null) and rows whose
     * ids it may have chosen too. A board that already has that id, and that the actor may read, is
     * returned as it is: the client is repeating a create whose answer it lost.
     */
    public Created<Board> create(Actor actor, String id, BoardDetails details, List<BoardRow> rows) {
        String boardId = ClientIds.chosenOrNew(id, "/id");
        Optional<Board> existing = repository.findById(boardId);
        if (existing.isPresent()) {
            if (access.permits(actor, Permission.BOARD_READ, BoardScopedResources.protectedResource(existing.get()))) {
                return new Created<>(existing.get(), false);
            }
            throw ClientIds.inUse("/id");
        }
        List<BoardRow> named = new ArrayList<>();
        for (int index = 0; index < rows.size(); index++) {
            BoardRow row = rows.get(index);
            named.add(new BoardRow(ClientIds.chosenOrNew(row.id(), "/rows/" + index + "/id"), row.layout(),
                    row.contentWidth()));
        }
        Ownership ownership = new Ownership(actor.organizationId(), actor.userId());
        return new Created<>(repository.save(Board.create(boardId, ownership, details.validated(),
                lifecycle.initialState(), named, clock.instant())), true);
    }

    @PreAuthorize("hasPermission(#id, 'Board', 'board:edit')")
    public Board describe(Actor actor, String id, BoardDetails details, ExpectedVersion expected) {
        BoardDetails valid = details.validated();
        return change(actor, id, expected, board -> board.withDetails(valid, clock.instant()));
    }

    /** Removing a board is the strongest change an owner makes, so it needs {@code board:archive}. */
    @PreAuthorize("hasPermission(#id, 'Board', 'board:archive')")
    public void delete(Actor actor, String id, ExpectedVersion expected) {
        expected.check(board(actor, id));
        if (!repository.deleteById(id)) {
            throw new ResourceNotFoundException("board", id);
        }
        // Identity removes the board's shares (SPEC-INC-01c3, decision 2).
        events.publishEvent(new ProtectedResourceRemoved(Scope.BOARD, id));
    }

    @PreAuthorize("hasPermission(#boardId, 'Board', 'board:edit')")
    public Board addRow(Actor actor, String boardId, RowLayout layout, ExpectedVersion expected) {
        return addRow(actor, boardId, new BoardRow(null, layout), expected).value();
    }

    /**
     * Adds a row with the id the client chose. If the board already has a row with that id, the board
     * is returned unchanged, before {@code If-Match} is checked: a repeated create carries the version
     * from before its first attempt.
     */
    @PreAuthorize("hasPermission(#boardId, 'Board', 'board:edit')")
    public Created<Board> addRow(Actor actor, String boardId, BoardRow row, ExpectedVersion expected) {
        String id = ClientIds.chosenOrNew(row.id(), "/id");
        Board current = board(actor, boardId);
        if (current.row(id).isPresent()) {
            return new Created<>(current, false);
        }
        return new Created<>(change(actor, boardId, expected,
                board -> board.withRowAdded(new BoardRow(id, row.layout(), row.contentWidth()), clock.instant())), true);
    }

    @PreAuthorize("hasPermission(#boardId, 'Board', 'board:edit')")
    public Board changeRow(Actor actor, String boardId, String rowId, RowLayout layout, String contentWidth,
            ExpectedVersion expected) {
        return change(actor, boardId, expected,
                board -> board.withRow(rowId, layout, contentWidth, clock.instant()));
    }

    @PreAuthorize("hasPermission(#boardId, 'Board', 'board:edit')")
    public Board removeRow(Actor actor, String boardId, String rowId, ExpectedVersion expected) {
        return change(actor, boardId, expected, board -> board.withoutRow(rowId, clock.instant()));
    }

    /** Every gadget instance on the boards the actor may read, with the board that holds it. */
    public List<PlacedGadget> gadgetInstances(Actor actor) {
        return boards(actor).stream()
                .flatMap(board -> board.gadgets().stream().map(gadget -> new PlacedGadget(board, gadget)))
                .toList();
    }

    @PreAuthorize("hasPermission(#id, 'GadgetInstance', 'board:read')")
    public PlacedGadget gadgetInstance(Actor actor, String id) {
        Board board = boardHolding(actor, id);
        return new PlacedGadget(board, board.gadget(id).orElseThrow());
    }

    /**
     * Places a new gadget instance on a board.
     *
     * @param gadget the instance; its id is the one the client chose, or null to have one chosen. If the
     *        board already holds an instance with that id, it is returned unchanged (a repeated create).
     */
    @PreAuthorize("hasPermission(#boardId, 'Board', 'board:edit')")
    public Created<PlacedGadget> addGadgetInstance(Actor actor, String boardId, GadgetInstance gadget,
            ExpectedVersion expected) {
        String id = ClientIds.chosenOrNew(gadget.id(), "/id");
        Optional<Board> holder = repository.findByGadgetInstanceId(id);
        if (holder.isPresent()) {
            if (!holder.get().id().equals(boardId)) {
                throw ClientIds.inUse("/id");
            }
            Board current = board(actor, boardId);
            return new Created<>(new PlacedGadget(current, current.gadget(id).orElseThrow()), false);
        }
        GadgetInstance placed = new GadgetInstance(id, gadget.type(), gadget.title(), gadget.rowId(),
                gadget.column(), gadget.order(), gadget.properties());
        Board board = change(actor, boardId, expected,
                current -> current.withGadgetPlaced(placed, clock.instant()));
        return new Created<>(new PlacedGadget(board, board.gadget(placed.id()).orElseThrow()), true);
    }

    /** Replaces a gadget instance's title, properties, or position. Its id and type never change. */
    @PreAuthorize("hasPermission(#gadget.id(), 'GadgetInstance', 'board:edit')")
    public PlacedGadget updateGadgetInstance(Actor actor, GadgetInstance gadget, ExpectedVersion expected) {
        Board holder = boardHolding(actor, gadget.id());
        Board board = change(actor, holder.id(), expected, current -> current.withGadgetPlaced(gadget, clock.instant()));
        return new PlacedGadget(board, board.gadget(gadget.id()).orElseThrow());
    }

    @PreAuthorize("hasPermission(#id, 'GadgetInstance', 'board:edit')")
    public Board removeGadgetInstance(Actor actor, String id, ExpectedVersion expected) {
        Board holder = boardHolding(actor, id);
        return change(actor, holder.id(), expected, board -> board.withoutGadget(id, clock.instant()));
    }

    private Board boardHolding(Actor actor, String gadgetInstanceId) {
        return repository.findByGadgetInstanceId(gadgetInstanceId)
                .orElseThrow(() -> new ResourceNotFoundException("gadget instance", gadgetInstanceId));
    }

    /**
     * Loads the board, checks it is at a version the caller expects, applies the change, and saves.
     * The repository saves only over the version loaded here, so a change that raced this one
     * makes this save fail with {@link BoardVersionConflictException} instead of being lost.
     */
    private Board change(Actor actor, String boardId, ExpectedVersion expected, UnaryOperator<Board> change) {
        Board current = board(actor, boardId);
        expected.check(current);
        if (!current.state().editable()) {
            throw new ProblemException(ProblemType.BOARD_READ_ONLY, "The board is " + current.state().name()
                    + ", so its details, rows, and gadgets cannot change.", List.of(), remedies(actor, current));
        }
        return repository.save(change.apply(current));
    }

    /** What a refused change can do next: read the board as it is, or take a transition the actor may. */
    private Map<String, String> remedies(Actor actor, Board board) {
        Map<String, String> remedies = new LinkedHashMap<>();
        remedies.put("current", BoardRepresentations.boardHref(board.id()));
        links.transitions(actor, board).forEach((relation, link) -> remedies.put(relation,
                String.valueOf(((Map<?, ?>) link).get("href"))));
        return remedies;
    }


    /**
     * Whether the actor holds {@code permission} on the board, decided as the board's own links and
     * endpoints decide it. For other modules that act on boards with a permission of their own, such as
     * pinning an answer ({@code answer:pin}).
     */
    public boolean permits(Actor actor, Permission permission, Board board) {
        return access.permits(actor, permission, BoardScopedResources.protectedResource(board));
    }

    /** A gadget instance together with the board it sits on, which its representation needs. */
    public record PlacedGadget(Board board, GadgetInstance gadget) {
    }
}
