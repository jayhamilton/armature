package com.addf.backend.armature.agent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.agent.AgentTools.ComposedGadget;
import com.addf.backend.armature.agent.AgentTools.ComposedRow;
import com.addf.backend.armature.answer.Answer;
import com.addf.backend.armature.answer.AnswerGadget;
import com.addf.backend.armature.answer.AnswerService;
import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardComposition;
import com.addf.backend.armature.board.BoardCompositionService;
import com.addf.backend.armature.board.BoardProposal;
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
                } else if (gadget.type() == null || library.entry(gadget.type()).isEmpty()) {
                    unknown.add("'" + gadget.type() + "'");
                    continue;
                } else {
                    properties = library.newGadget(gadget.type(), gadget.title(), gadget.values());
                }
                gadgets.add(new BoardProposal.ProposedGadget(gadget.id(), existing == null ? library.componentType(gadget.type()) : null,
                        gadget.title(), gadget.column(), properties));
            }
            proposedRows.add(new BoardProposal.ProposedRow(row.id(), row.layout() == null ? "one_col" : row.layout(),
                    gadgets));
        }
        return new BoardProposal(title, description == null && base != null ? base.details().description()
                : description, proposedRows);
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
