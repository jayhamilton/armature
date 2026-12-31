package com.addf.backend.armature.board;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.lifecycle.TransitionNotAllowedException;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The only way board compositions are made and moved through their lifecycle (SPEC-INC-03, 03a), and,
 * through them, the one way a whole board is reshaped in a single change. The assistant's
 * {@code compose_board} tool (03b) and the {@code /boardComposition} resource both call it.
 *
 * <p>Board reads go through {@link BoardService}, so a board the actor may not read is not found here
 * either (ADR-0024); what may be changed is asked of {@link AccessPolicy}, the same rules the board's
 * own links and endpoints use.
 */
@Service
public class BoardCompositionService {

    private final BoardCompositionRepository compositions;
    private final BoardRepository boards;
    private final BoardService boardService;
    private final BoardCompositionLifecycle lifecycle;
    private final BoardLifecycle boardLifecycle;
    private final AccessPolicy access;
    private final BoardCompositionLinks links;
    private final Clock clock = Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));

    public BoardCompositionService(BoardCompositionRepository compositions, BoardRepository boards,
            BoardService boardService, BoardCompositionLifecycle lifecycle, BoardLifecycle boardLifecycle,
            AccessPolicy access, BoardCompositionLinks links) {
        this.compositions = compositions;
        this.boards = boards;
        this.boardService = boardService;
        this.lifecycle = lifecycle;
        this.boardLifecycle = boardLifecycle;
        this.access = access;
        this.links = links;
    }

    /**
     * Proposes a new shape for a board, or a new board when {@code boardId} is null. Nothing on the
     * board changes until the composition is applied.
     */
    @Transactional
    public BoardComposition propose(Actor actor, String boardId, BoardProposal proposal) {
        Board base = null;
        String target = UUID.randomUUID().toString();
        if (boardId != null) {
            base = boardService.board(actor, boardId);
            require(actor, Permission.BOARD_EDIT, base);
            target = base.id();
        }
        return compositions.save(BoardComposition.propose(UUID.randomUUID().toString(), actor.organizationId(),
                actor.userId(), target, base, proposal.resolved(base), lifecycle.initialState(), clock.instant()));
    }

    /** A composition the actor proposed; anyone else's is not found (decision 6). */
    public BoardComposition composition(Actor actor, String id) {
        return compositions.findById(id)
                .filter(composition -> composition.authorId().equals(actor.userId())
                        && composition.organizationId().equals(actor.organizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("board composition", id));
    }

    /** The actor's own compositions, newest first. */
    public List<BoardComposition> compositions(Actor actor) {
        return compositions.findByAuthor(actor.organizationId(), actor.userId());
    }

    /**
     * Applies a proposed composition in one save of the board, at the version it was proposed from, and
     * keeps the board as it was for undo. A new board is created, owned by the actor.
     */
    @Transactional
    public BoardComposition apply(Actor actor, String id) {
        BoardComposition composition = composition(actor, id);
        CompositionState next = fire(actor, composition, CompositionEvent.APPLY);
        BoardProposal proposal = composition.proposal();
        if (composition.newBoard()) {
            BoardDetails details = new BoardDetails(proposal.title(), proposal.description(), null, null).validated();
            Board created = boards.save(Board.create(composition.boardId(),
                    new Ownership(actor.organizationId(), actor.userId()), details, boardLifecycle.initialState(),
                    proposal.boardRows(), proposal.gadgetInstances(), clock.instant()));
            return compositions.save(composition.transitioned(next, clock.instant(), null, created.version()));
        }
        Board board = changeable(actor, composition, composition.baseVersion(), Permission.BOARD_EDIT);
        Board applied = boards.save(board.withShape(details(proposal, board), proposal.boardRows(),
                proposal.gadgetInstances(), clock.instant()));
        return compositions.save(composition.transitioned(next, clock.instant(), BoardProposal.of(board),
                applied.version()));
    }

    /** Turns a proposal down; the board does not change. */
    @Transactional
    public BoardComposition reject(Actor actor, String id) {
        BoardComposition composition = composition(actor, id);
        CompositionState next = fire(actor, composition, CompositionEvent.REJECT);
        if (!composition.newBoard()) {
            require(actor, Permission.BOARD_EDIT, boardService.board(actor, composition.boardId()));
        }
        return compositions.save(composition.transitioned(next, clock.instant()));
    }

    /**
     * Puts the board back as it was before the apply, as one more change, while nobody has changed it
     * since (decision 5). Undoing a composition that made a new board removes that board.
     */
    @Transactional
    public BoardComposition undo(Actor actor, String id) {
        BoardComposition composition = composition(actor, id);
        CompositionState next = fire(actor, composition, CompositionEvent.UNDO);
        if (composition.newBoard()) {
            changeable(actor, composition, composition.appliedVersion(), Permission.BOARD_ARCHIVE);
            boardService.delete(actor, composition.boardId(), ExpectedVersion.of(composition.appliedVersion()));
        } else {
            Board board = changeable(actor, composition, composition.appliedVersion(), Permission.BOARD_EDIT);
            BoardProposal previous = composition.previous();
            boards.save(board.withShape(details(previous, board), previous.boardRows(), previous.gadgetInstances(),
                    clock.instant()));
        }
        return compositions.save(composition.transitioned(next, clock.instant()));
    }

    /** The composition's next state, or {@code transition-not-allowed} naming what the actor may do instead. */
    private CompositionState fire(Actor actor, BoardComposition composition, CompositionEvent event) {
        try {
            return lifecycle.fire(composition.state(), event);
        } catch (TransitionNotAllowedException refused) {
            throw new ProblemException(ProblemType.TRANSITION_NOT_ALLOWED, "A " + composition.state().name()
                    + " composition cannot be " + event.pastParticiple() + ".",
                    List.of(), remedies(actor, composition));
        }
    }

    /**
     * The board the composition changes, if the actor may change it and it is still at the version the
     * composition expects: otherwise {@code composition-out-of-date}, or {@code board-read-only} for a
     * board in a state that refuses changes.
     */
    private Board changeable(Actor actor, BoardComposition composition, long expectedVersion, Permission permission) {
        Board board = boardService.board(actor, composition.boardId());
        require(actor, permission, board);
        if (board.version() != expectedVersion) {
            Map<String, String> remedies = remedies(actor, composition);
            remedies.put("current", BoardRepresentations.boardHref(board.id()));
            throw new ProblemException(ProblemType.COMPOSITION_OUT_OF_DATE, "The board is at version "
                    + board.version() + ", but this composition expects version " + expectedVersion
                    + ". Read the board and propose again.", List.of(), remedies);
        }
        if (!board.state().editable()) {
            throw new ProblemException(ProblemType.BOARD_READ_ONLY, "The board is " + board.state().name()
                    + ", so its details, rows, and gadgets cannot change.", List.of(),
                    Map.of("current", BoardRepresentations.boardHref(board.id())));
        }
        return board;
    }

    private void require(Actor actor, Permission permission, Board board) {
        if (!access.permits(actor, permission, BoardScopedResources.protectedResource(board))) {
            throw NotPermittedException.missing(permission.code(), BoardScopedResources.TYPE, board.id());
        }
    }

    /** The composition itself, and the transitions the actor may still take on it. */
    private Map<String, String> remedies(Actor actor, BoardComposition composition) {
        Map<String, String> remedies = new LinkedHashMap<>();
        links.composition(actor, composition).forEach((relation, link) -> {
            if (link instanceof Map<?, ?> map && !relation.equals("self")) {
                remedies.put(relation, String.valueOf(map.get("href")));
            }
        });
        remedies.put("composition", BoardCompositionRepresentations.href(composition.id()));
        return remedies;
    }

    /** A proposal's title and description, with the board's icon, width, and illustration, which a proposal leaves alone. */
    private static BoardDetails details(BoardProposal proposal, Board board) {
        return new BoardDetails(proposal.title(), proposal.description(), board.details().icon(),
                board.details().contentWidth(), board.details().illustration()).validated();
    }
}
