package com.addf.backend.armature.answer;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardDetails;
import com.addf.backend.armature.board.BoardRepresentations;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.BoardService.PlacedGadget;
import com.addf.backend.armature.board.ExpectedVersion;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.board.BoardRow;
import com.addf.backend.armature.board.RowLayout;
import com.addf.backend.armature.datasource.GadgetDataChanged;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.lifecycle.TransitionNotAllowedException;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * The only way answers are pinned and pinned answers change (SPEC-INC-05, 05b). Each change is one
 * transaction that saves the pinned answer and publishes its fact, so the two never disagree.
 * {@link PinnedAnswerRefresher} decides when to refresh and reads the data between these steps, outside
 * any transaction, so a slow data source never holds one open.
 */
@Service
public class PinnedAnswerService {

    /** The title of the board a pin goes to when the person has no board to pin to yet (decision 6). */
    public static final String DEFAULT_BOARD = "Pinned answers";

    private final PinnedAnswerRepository pinned;
    private final AnswerService answers;
    private final BoardService boards;
    private final PinnedAnswerLifecycle lifecycle;
    private final ApplicationEventPublisher events;
    private final Clock clock = Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));

    public PinnedAnswerService(PinnedAnswerRepository pinned, AnswerService answers, BoardService boards,
            PinnedAnswerLifecycle lifecycle, ApplicationEventPublisher events) {
        this.pinned = pinned;
        this.answers = answers;
        this.boards = boards;
        this.lifecycle = lifecycle;
        this.events = events;
    }

    /**
     * Pins an answer: a one column row with the answer's gadget at the bottom of the board, and a
     * {@code FRESH} pinned answer for it. Without a board, the one the actor last pinned to, else a new
     * {@value #DEFAULT_BOARD} board.
     *
     * @throws ProblemException {@code answer-already-pinned}, {@code not-permitted} without
     *         {@code answer:pin} on the board, or {@code board-read-only}
     */
    @Transactional
    public PinnedAnswer pin(Actor actor, String answerId, String boardId) {
        Answer answer = answers.answer(actor, answerId);
        Optional<PinnedAnswer> earlier = pinned.findByAnswer(answer.id());
        if (earlier.isPresent()) {
            throw new ProblemException(ProblemType.ANSWER_ALREADY_PINNED, "This answer is already on the board '"
                    + earlier.get().boardId() + "'. Each answer is pinned once; ask again to pin it somewhere else.",
                    List.of(), Map.of("pinnedAnswer", PinnedAnswerRepresentations.href(earlier.get().id())));
        }
        Board board = boardId == null || boardId.isBlank() ? defaultBoard(actor) : boards.board(actor, boardId);
        requirePinnable(actor, board);
        String rowId = UUID.randomUUID().toString();
        boards.addRow(actor, board.id(), new BoardRow(rowId, RowLayout.ONE_COL), ExpectedVersion.any());
        AnswerGadget gadget = answer.gadget();
        PlacedGadget placed = boards.addGadgetInstance(actor, board.id(), new GadgetInstance(null, gadget.type(),
                gadget.title(), rowId, 0, 0, new LinkedHashMap<>(gadget.properties())), ExpectedVersion.any()).value();
        PinnedAnswer made = pinned.save(PinnedAnswer.pin(UUID.randomUUID().toString(), answer, board.id(),
                placed.gadget().id(), lifecycle.initialState(), clock.instant()));
        events.publishEvent(new AnswerPinned(UUID.randomUUID(), made.creationDate(), made.id(), made.organizationId(),
                actor.userId(), answer.id(), board.id(), made.gadgetId()));
        return made;
    }

    /** A pinned answer the actor pinned; anyone else's is not found. */
    public PinnedAnswer pinnedAnswer(Actor actor, String id) {
        return pinned.findById(id)
                .filter(found -> found.ownerId().equals(actor.userId())
                        && found.organizationId().equals(actor.organizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("pinned answer", id));
    }

    /** The actor's own pinned answers, newest first. */
    public List<PinnedAnswer> pinnedAnswers(Actor actor) {
        return pinned.findByOwner(actor.organizationId(), actor.userId());
    }

    /** The pinned answer made from this answer, if it is pinned. */
    public Optional<PinnedAnswer> pinnedFrom(Answer answer) {
        return pinned.findByAnswer(answer.id());
    }

    /**
     * Checks that the actor may refresh the pinned answer now, before a refresh is asked for.
     *
     * @throws ProblemException {@code transition-not-allowed} while a refresh is running
     */
    public PinnedAnswer refreshable(Actor actor, String id) {
        PinnedAnswer found = pinnedAnswer(actor, id);
        if (!found.state().allowedEvents().contains(PinnedAnswerEvent.REFRESH)) {
            throw new ProblemException(ProblemType.TRANSITION_NOT_ALLOWED, "A " + found.state().name()
                    + " pinned answer cannot be refreshed: a refresh is running now. Read it again in a moment.",
                    List.of(), Map.of("pinnedAnswer", PinnedAnswerRepresentations.href(found.id())));
        }
        return found;
    }

    /** {@code FRESH} to {@code STALE}: its data may have changed. Nothing happens in any other state. */
    @Transactional
    public Optional<PinnedAnswer> markStale(String id) {
        return fire(id, PinnedAnswerEvent.MARK_STALE).map(next -> save(next));
    }

    /** Starts a refresh: {@code REFRESHING}, or empty when the state refuses or another refresh won. */
    @Transactional
    public Optional<PinnedAnswer> beginRefresh(String id) {
        return fire(id, PinnedAnswerEvent.REFRESH).map(next -> save(next));
    }

    /** A refresh read the data: {@code FRESH} with it, and the open boards told when it changed. */
    @Transactional
    public PinnedAnswer succeed(PinnedAnswer refreshing, JsonNode value, RefreshCause cause) {
        boolean changed = !refreshing.value().equals(value);
        PinnedAnswer fresh = pinned.save(refreshing.refreshed(lifecycle.fire(refreshing.state(), PinnedAnswerEvent.SUCCEED),
                value, clock.instant()));
        events.publishEvent(new PinnedAnswerRefreshed(UUID.randomUUID(), fresh.lastUpdate(), fresh.id(),
                fresh.organizationId(), fresh.boardId(), fresh.gadgetId(), changed, cause.value()));
        if (changed) {
            events.publishEvent(new GadgetDataChanged(fresh.boardId(), fresh.gadgetId()));
        }
        return fresh;
    }

    /** A refresh could not read the data: {@code FAILED}, keeping the value it had. */
    @Transactional
    public PinnedAnswer fail(PinnedAnswer refreshing, RefreshFailure why) {
        PinnedAnswer failed = pinned.save(refreshing.failed(lifecycle.fire(refreshing.state(), PinnedAnswerEvent.FAIL),
                why, clock.instant()));
        events.publishEvent(new PinnedAnswerRefreshFailed(UUID.randomUUID(), failed.lastUpdate(), failed.id(),
                failed.organizationId(), failed.boardId(), failed.gadgetId(), why.type()));
        return failed;
    }

    /** Forgets a pinned answer whose gadget is gone (decision 7); its answer can be pinned again. */
    @Transactional
    public void forget(PinnedAnswer gone) {
        pinned.delete(gone.id());
    }

    private Optional<PinnedAnswer> fire(String id, PinnedAnswerEvent event) {
        return pinned.findById(id).flatMap(found -> {
            try {
                return Optional.of(found.transitioned(lifecycle.fire(found.state(), event), clock.instant()));
            } catch (TransitionNotAllowedException refused) {
                return Optional.empty();
            }
        });
    }

    private PinnedAnswer save(PinnedAnswer next) {
        return pinned.save(next);
    }

    /** The board last pinned to that may still take a pin, else a new board (decision 6). */
    private Board defaultBoard(Actor actor) {
        for (PinnedAnswer earlier : pinned.findByOwner(actor.organizationId(), actor.userId())) {
            try {
                Board board = boards.board(actor, earlier.boardId());
                if (board.state().editable() && boards.permits(actor, Permission.ANSWER_PIN, board)) {
                    return board;
                }
            } catch (ProblemException gone) {
                // That board is gone or no longer readable; look at the next one.
            }
        }
        return boards.create(actor, new BoardDetails(DEFAULT_BOARD, "Answers pinned from the assistant, kept current.",
                null, null), List.of());
    }

    private void requirePinnable(Actor actor, Board board) {
        if (!boards.permits(actor, Permission.ANSWER_PIN, board)) {
            throw NotPermittedException.missing(Permission.ANSWER_PIN.code(), "Board", board.id());
        }
        if (!board.state().editable()) {
            throw new ProblemException(ProblemType.BOARD_READ_ONLY, "The board is " + board.state().name()
                    + ", so nothing can be pinned to it.", List.of(),
                    Map.of("current", BoardRepresentations.boardHref(board.id())));
        }
    }
}
