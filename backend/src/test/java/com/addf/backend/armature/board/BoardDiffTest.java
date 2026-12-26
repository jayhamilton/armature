package com.addf.backend.armature.board;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.board.BoardProposal.ProposedGadget;
import com.addf.backend.armature.board.BoardProposal.ProposedRow;
import com.addf.backend.armature.problem.InvalidRequestException;
import org.junit.jupiter.api.Test;

/** A proposal's diff against its board (SPEC-INC-03, scope 3), and the shape applying it gives the board. */
class BoardDiffTest {

    private static final Instant NOW = Instant.parse("2026-12-21T12:00:00Z");

    /** Two rows: r1 (two columns) holds a and b in column 0, c in column 1; r2 holds d. */
    private final Board board = Board.create("b", new Ownership("org", "alice"),
            new BoardDetails("Sales", "Monthly", "bar_chart", "full"), new Draft(),
            List.of(new BoardRow("r1", RowLayout.TWO_COL_EQUAL), new BoardRow("r2", RowLayout.ONE_COL)),
            List.of(gadget("a", "r1", 0, 0), gadget("b", "r1", 0, 1), gadget("c", "r1", 1, 0), gadget("d", "r2", 0, 0)),
            NOW);

    @Test
    void theSameBoardProposedAgainChangesNothing() {
        BoardProposal same = BoardProposal.of(board).resolved(board);
        assertThat(BoardDiff.between(board, same)).isEmpty();
    }

    @Test
    void keptMovedChangedAddedAndRemovedAreEachListedOnce() {
        BoardProposal proposal = new BoardProposal("Sales 2027", "Monthly", List.of(
                new ProposedRow("r1", "three_col_equal", List.of(
                        new ProposedGadget("b", "Bar", "b", 0, Map.of()),
                        new ProposedGadget("a", "Bar", "a", 0, Map.of()),
                        new ProposedGadget(null, "Table", "New table", 2, Map.of()),
                        new ProposedGadget("d", "Bar", "Renamed d", 1, Map.of()))),
                new ProposedRow(null, "one_col", List.of()))).resolved(board);

        List<BoardChange> changes = BoardDiff.between(board, proposal);

        assertThat(changes).extracting(BoardChange::op, BoardChange::gadget).containsExactlyInAnyOrder(
                org.assertj.core.groups.Tuple.tuple("retitleBoard", null),
                org.assertj.core.groups.Tuple.tuple("removeRow", null),
                org.assertj.core.groups.Tuple.tuple("changeRowLayout", null),
                org.assertj.core.groups.Tuple.tuple("addRow", null),
                org.assertj.core.groups.Tuple.tuple("removeGadget", "c"),
                org.assertj.core.groups.Tuple.tuple("moveGadget", "b"),
                org.assertj.core.groups.Tuple.tuple("moveGadget", "a"),
                org.assertj.core.groups.Tuple.tuple("addGadget", proposal.rows().get(0).gadgets().get(2).id()),
                org.assertj.core.groups.Tuple.tuple("moveGadget", "d"),
                org.assertj.core.groups.Tuple.tuple("changeGadget", "d"));
        assertThat(changes).filteredOn(change -> change.op().equals("removeRow")).singleElement()
                .satisfies(change -> assertThat(change.row()).isEqualTo("r2"));
    }

    @Test
    void applyingTheShapeKeepsIdsAndOrdersEachColumn() {
        BoardProposal proposal = new BoardProposal("Sales", "Monthly", List.of(new ProposedRow("r1", "two_col_equal",
                List.of(new ProposedGadget("c", "Bar", "c", 0, Map.of()), new ProposedGadget("a", "Bar", "a", 0, Map.of())))))
                .resolved(board);
        Board shaped = board.withShape(board.details(), proposal.boardRows(), proposal.gadgetInstances(), NOW);
        assertThat(shaped.version()).isEqualTo(board.version() + 1);
        assertThat(shaped.column("r1", 0)).extracting(GadgetInstance::id).containsExactly("c", "a");
        assertThat(shaped.rows()).extracting(BoardRow::id).containsExactly("r1");
        assertThat(shaped.gadget("b")).isEmpty();
    }

    @Test
    void aProposalNamingSomethingTheBoardDoesNotHaveIsRefusedWithPointers() {
        BoardProposal proposal = new BoardProposal(" ", null, List.of(new ProposedRow("nope", "wide", List.of(
                new ProposedGadget("zzz", null, "x", 0, null)))));
        assertThatThrownBy(() -> proposal.resolved(board)).isInstanceOfSatisfying(InvalidRequestException.class,
                refused -> assertThat(refused.errors()).extracting(problem -> problem.pointer()).containsExactly(
                        "/proposal/title", "/proposal/rows/0/structure", "/proposal/rows/0/id",
                        "/proposal/rows/0/gadgets/0/@type", "/proposal/rows/0/gadgets/0/id"));
    }

    @Test
    void aNewBoardIsAllAdditions() {
        BoardProposal proposal = new BoardProposal("New", null, List.of(new ProposedRow(null, "one_col",
                List.of(new ProposedGadget(null, "Text", "Notes", null, null))))).resolved(null);
        assertThat(BoardDiff.between(null, proposal)).extracting(BoardChange::op).containsExactly("addRow", "addGadget");
    }

    private static GadgetInstance gadget(String id, String row, int column, int order) {
        return new GadgetInstance(id, "Bar", id, row, column, order, Map.of());
    }

    @Test
    void aCompositionKeepsARowsWidthUnlessItProposesAnother() {
        Board wide = new Board(board.id(), board.ownership(), board.details(), board.state(), board.version(),
                board.creationDate(), board.lastUpdate(),
                List.of(new BoardRow("r1", RowLayout.ONE_COL, "narrow"), new BoardRow("r2", RowLayout.ONE_COL)),
                List.of());
        BoardProposal proposal = new BoardProposal(board.details().title(), board.details().description(), List.of(
                new ProposedRow("r1", "one_col", List.of()), new ProposedRow("r2", "one_col", "full", List.of())))
                .resolved(wide);

        assertThat(proposal.boardRows()).extracting(BoardRow::contentWidth).containsExactly("narrow", "full");
        assertThat(BoardDiff.between(wide, proposal)).extracting(BoardChange::op).containsExactly("changeRowWidth");
        assertThat(BoardProposal.of(wide).boardRows()).isEqualTo(wide.rows());
    }
}
