package com.addf.backend.armature.agent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.addf.backend.armature.agent.AgentTools.ComposedGadget;
import com.addf.backend.armature.agent.AgentTools.ComposedRow;
import com.addf.backend.armature.answer.Answer;
import com.addf.backend.armature.answer.AnswerGadget;
import com.addf.backend.armature.answer.AnswerService;
import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardComposition;
import com.addf.backend.armature.board.BoardCompositionService;
import com.addf.backend.armature.board.BoardProposal;
import com.addf.backend.armature.board.BoardRow;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.datasource.DataView;
import com.addf.backend.armature.datasource.DataViewCatalog;
import com.addf.backend.armature.identity.AccessPolicy;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.Permission;
import com.addf.backend.armature.problem.NotPermittedException;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import org.springframework.stereotype.Component;

/**
 * What the assistant's {@code compose_board} and {@code answer_with_gadget} tools do, for any agent that acts for a
 * person: the assistant (as tools the model calls) and an A2A peer (as skills, SPEC-INC-08). Both get the same
 * proposal and the same answer, checked by the same services as the person.
 *
 * <p>Each method runs as the person ({@link ActingAs}), so method security sees them. A choice the library or the
 * catalog does not have (a gadget type, a data view) is an {@link UnknownChoice}: the caller decides how to say so,
 * the assistant by listing the choices to the model, a peer by failing its task. Every other refusal is the
 * services' own {@link ProblemException}.
 */
@Component
public class AgentActions {

    private static final Pattern MADE_UP_ID = Pattern.compile("|(?i:new)([-_ ].*)?");
    private final BoardService boards;
    private final BoardCompositionService compositions;
    private final GadgetLibrary library;
    private final DataViewCatalog views;
    private final AnswerService answers;
    private final AccessPolicy access;

    public AgentActions(BoardService boards, BoardCompositionService compositions, GadgetLibrary library,
            DataViewCatalog views, AnswerService answers, AccessPolicy access) {
        this.boards = boards;
        this.compositions = compositions;
        this.library = library;
        this.views = views;
        this.answers = answers;
        this.access = access;
    }

    /** A proposal that was stored, ready to apply. */
    public record Composed(BoardComposition composition) {
    }

    /** An answer read now, with the view it was read from. */
    public record Answered(Answer answer, DataView view, String componentType, String title,
            Map<String, Object> properties) {
    }

    /**
     * Proposes a whole board, as {@code compose_board} describes it: an existing board by {@code boardId} (keep the
     * ids of what stays), or a new board when it is null or blank.
     */
    public Composed compose(Actor actor, String boardId, String title, String description, List<ComposedRow> rows) {
        requirePeerGrant(actor, Permission.AGENT_COMPOSE);
        return ActingAs.actor(actor, () -> {
            Board base = boardId == null || boardId.isBlank() ? null : boards.board(actor, boardId);
            List<String> unknown = new ArrayList<>();
            BoardProposal proposal = proposal(base, title, description, rows == null ? List.of() : rows, unknown);
            if (!unknown.isEmpty()) {
                throw new UnknownChoice("There is no gadget type " + String.join(", ", unknown) + ".",
                        "Use only these types:\n" + library.catalog());
            }
            return new Composed(compositions.propose(actor, base == null ? null : base.id(), proposal));
        });
    }

    /** A gadget's change that was stored, and whether it is on the board already. */
    public record Updated(BoardComposition composition, String gadgetTitle, List<String> fields, boolean applied) {
    }

    /**
     * Changes some of one gadget's settings, as {@code update_gadget} describes it. The change is a composition like
     * any other, so it has a diff and an undo; with {@code applyNow} it is applied at once.
     *
     * @param named the gadget's id, title, or type in words
     * @param values the new values by field; the other fields stay as they are
     */
    public Updated updateGadget(Actor actor, String boardId, String named, Map<String, Object> values, boolean applyNow) {
        requirePeerGrant(actor, applyNow ? Permission.BOARD_EDIT : Permission.AGENT_COMPOSE);
        return ActingAs.actor(actor, () -> {
            Board board = boards.board(actor, boardId);
            GadgetInstance gadget = one(board, named);
            Map<String, Object> current = library.editable(gadget.type(), gadget.properties());
            checkFields(gadget, current, values);
            Map<String, Object> properties = library.changed(library.withPages(gadget.type(), gadget.properties()), values);
            String title = values.get("title") instanceof String given ? given : gadget.title();
            if (values.entrySet().stream().allMatch(value -> Objects.equals(value.getValue(), value.getKey().equals("title")
                    ? gadget.title() : current.get(value.getKey())))) {
                throw new UnknownChoice("The gadget '" + gadget.title() + "' already says exactly that.",
                        "Nothing changed. Tell the person so.");
            }
            if (!board.state().editable()) {
                // Refused before anything is stored: apply would refuse it too, and leave a proposal behind.
                throw new ProblemException(ProblemType.BOARD_READ_ONLY, "The board is " + board.state().name()
                        + ", so its gadgets cannot change.");
            }
            BoardComposition proposed = compositions.propose(actor, board.id(), only(board, gadget.id(), title, properties));
            return new Updated(applyNow ? compositions.apply(actor, proposed.id()) : proposed, title,
                    List.copyOf(values.keySet()), applyNow);
        });
    }

    private static GadgetInstance one(Board board, String named) {
        List<GadgetInstance> found = GadgetContents.named(board, named);
        if (found.size() == 1) {
            return found.getFirst();
        }
        String onBoard = board.gadgets().stream().map(gadget -> "- %s: '%s' (%s)".formatted(gadget.id(), gadget.title(),
                gadget.type())).collect(Collectors.joining("\n"));
        throw found.isEmpty()
                ? new UnknownChoice("The board has no gadget '" + named + "'.", board.gadgets().isEmpty()
                        ? "It has no gadgets. To add one, propose it with compose_board."
                        : "Give the id of one of these, or propose a new gadget with compose_board:\n" + onBoard)
                : new UnknownChoice("The board has " + found.size() + " gadgets that '" + named + "' could mean.",
                        "Give the id of the right one, or ask the person which they mean:\n" + onBoard);
    }

    /** Every field must be one the gadget has: a value dropped in silence would be reported as written. */
    private static void checkFields(GadgetInstance gadget, Map<String, Object> current, Map<String, Object> values) {
        if (values == null || values.isEmpty()) {
            throw new UnknownChoice("No values were given.", "Give the new value of at least one of these fields: "
                    + String.join(", ", current.keySet()) + ".");
        }
        List<String> unknown = values.keySet().stream().filter(key -> !current.containsKey(key)).toList();
        if (!unknown.isEmpty()) {
            throw new UnknownChoice("The gadget '" + gadget.title() + "' has no field " + String.join(", ", unknown)
                    + " that you can write.", "Nothing changed. Call update_gadget again with these fields: "
                    + String.join(", ", current.keySet()) + ".");
        }
        values.forEach((key, value) -> {
            if (GadgetContents.addsAnEmbed(current.get(key), value)) {
                throw new UnknownChoice("The assistant cannot add pictures or embedded pages to a gadget.",
                        "Nothing changed. Write it again as text only; the person can add a picture in the gadget's editor.");
            }
        });
    }

    /** The board as it is, but for one gadget. */
    private static BoardProposal only(Board board, String gadgetId, String title, Map<String, Object> properties) {
        List<BoardProposal.ProposedRow> rows = new ArrayList<>();
        for (BoardRow row : board.rows()) {
            List<BoardProposal.ProposedGadget> gadgets = new ArrayList<>();
            for (int column = 0; column < row.layout().columnCount(); column++) {
                for (GadgetInstance gadget : board.column(row.id(), column)) {
                    boolean changed = gadget.id().equals(gadgetId);
                    gadgets.add(new BoardProposal.ProposedGadget(gadget.id(), null, changed ? title : null, column,
                            changed ? properties : null));
                }
            }
            rows.add(new BoardProposal.ProposedRow(row.id(), row.layout().value(), gadgets));
        }
        return new BoardProposal(board.details().title(), board.details().description(), rows);
    }

    /** Applies a composition the actor proposed. */
    public BoardComposition apply(Actor actor, String compositionId) {
        // An existing board's apply is checked by the policy; a new board has no board to check yet.
        requirePeerGrant(actor, Permission.BOARD_EDIT);
        return ActingAs.actor(actor, () -> compositions.apply(actor, compositionId));
    }

    /**
     * Reads one data view now and keeps the answer, as {@code answer_with_gadget} describes it.
     *
     * @param title a title for the gadget, or null for the view's own
     * @param type a gadget type instead of the view's own, or null
     */
    public Answered answer(Actor actor, String question, String view, String title, String type) {
        requirePeerGrant(actor, Permission.ANSWER_PIN);
        DataView found = views.view(view, actor.organizationId()).orElseThrow(() -> new UnknownChoice(
                "There is no data view '" + view + "'.", "Use one of these ids:\n" + views.catalog(actor.organizationId())));
        String gadgetType = type == null || type.isBlank() ? found.gadgetType() : type.strip();
        if (library.entry(gadgetType).isEmpty()) {
            throw new UnknownChoice("There is no gadget type '" + gadgetType + "'.",
                    "Leave type out, or use one of these:\n" + library.catalog());
        }
        String gadgetTitle = title == null || title.isBlank() ? found.title() : title.strip();
        Map<String, Object> properties = new LinkedHashMap<>(library.newGadget(gadgetType, gadgetTitle, found.values()));
        properties.put("dataSource", found.dataSource());
        String componentType = library.componentType(gadgetType);
        Answer answer = ActingAs.actor(actor, () -> answers.answer(actor, question,
                new AnswerGadget(componentType, gadgetTitle, properties)));
        return new Answered(answer, found, componentType, gadgetTitle, properties);
    }

    /**
     * An agent acting for the person (an A2A peer, SPEC-INC-08) must have been granted what the action needs, even
     * where no board exists yet to ask the policy about. A person acting themselves always passes.
     */
    private void requirePeerGrant(Actor actor, Permission permission) {
        if (!access.peerGrants(actor, permission)) {
            throw new NotPermittedException("The agent acting for this person was not granted '" + permission.code()
                    + "'. Ask for that scope when exchanging the person's token.");
        }
    }

    /** Turns proposed rows into a proposal; gadget types the library lacks are collected, not proposed. */
    private BoardProposal proposal(Board base, String title, String description, List<ComposedRow> rows,
            List<String> unknown) {
        List<BoardProposal.ProposedRow> proposedRows = new ArrayList<>();
        for (ComposedRow row : rows) {
            List<BoardProposal.ProposedGadget> gadgets = new ArrayList<>();
            for (ComposedGadget gadget : row.gadgets() == null ? List.<ComposedGadget>of() : row.gadgets()) {
                GadgetInstance existing = base == null || gadget.id() == null ? null : base.gadget(gadget.id()).orElse(null);
                Map<String, Object> properties;
                if (existing != null) {
                    properties = gadget.values() == null || gadget.values().isEmpty() ? null
                            : library.changed(existing.properties(), gadget.values());
                } else if (gadget.type() == null || gadget.type().isBlank()) {
                    throw new UnknownChoice("The gadget '" + gadget.title() + "' has neither the id of a gadget on the board nor a type.",
                            "Call compose_board again: to keep a gadget give its id from navigate_boards, and to add one leave "
                                    + "out the id and give its type.");
                } else if (library.entry(gadget.type()).isEmpty()) {
                    unknown.add("'" + gadget.type() + "'");
                    continue;
                } else {
                    properties = library.newGadget(gadget.type(), gadget.title(), gadget.values());
                }
                gadgets.add(new BoardProposal.ProposedGadget(idOnBoard(gadget.id()), existing == null ? library.componentType(gadget.type()) : null,
                        gadget.title(), gadget.column(), properties));
            }
            proposedRows.add(new BoardProposal.ProposedRow(idOnBoard(row.id()), row.layout() == null ? "one_col" : row.layout(),
                    gadgets));
        }
        return new BoardProposal(title, description == null && base != null ? base.details().description()
                : description, proposedRows);
    }

    /**
     * An id as the proposal takes it: null, so new, for one like "new-row-1", which a small model makes up for what it
     * adds. Any id that could be a real one stays, so that one the board does not have is still refused.
     */
    private static String idOnBoard(String given) {
        return given != null && MADE_UP_ID.matcher(given.strip()).matches() ? null : given;
    }

    /**
     * A choice the request named that Armature does not have. {@link #guidance()} lists the choices there are.
     */
    public static class UnknownChoice extends ProblemException {

        private final String guidance;

        UnknownChoice(String detail, String guidance) {
            super(ProblemType.INVALID_REQUEST, detail);
            this.guidance = guidance;
        }

        public String guidance() {
            return guidance;
        }
    }
}
