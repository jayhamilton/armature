package com.addf.backend.armature.board;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The whole board a composition proposes (SPEC-INC-03, decision 2): its title and description, its rows
 * in order, and each row's gadgets, listed column by column from the top. A row or gadget that carries
 * the id of one already on the board is that row or gadget; one without an id is new.
 *
 * <p>The same shape is the wire format and what storage keeps, so it uses the names resources use
 * ({@code structure}, {@code @type}).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record BoardProposal(String title, String description, List<ProposedRow> rows) {

    public BoardProposal {
        rows = rows == null ? List.of() : List.copyOf(rows);
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ProposedRow(String id, String structure, String contentWidth, List<ProposedGadget> gadgets) {
        public ProposedRow {
            gadgets = gadgets == null ? List.of() : List.copyOf(gadgets);
        }

        /** A row whose width is not proposed: a row on the board keeps its own, a new one takes the board's. */
        public ProposedRow(String id, String structure, List<ProposedGadget> gadgets) {
            this(id, structure, null, gadgets);
        }
    }

    /** @param column the column in its row, 0 when left out */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ProposedGadget(String id, @JsonProperty("@type") String type, String title, Integer column,
            Map<String, Object> properties) {
        int columnOrFirst() {
            return column == null ? 0 : column;
        }
    }

    /** A board as it is now, as a proposal: every row and gadget keeps its id. Undo applies it. */
    static BoardProposal of(Board board) {
        List<ProposedRow> rows = board.rows().stream().map(row -> {
            List<ProposedGadget> gadgets = new ArrayList<>();
            for (int column = 0; column < row.layout().columnCount(); column++) {
                for (GadgetInstance gadget : board.column(row.id(), column)) {
                    gadgets.add(new ProposedGadget(gadget.id(), gadget.type(), gadget.title(), column,
                            gadget.properties()));
                }
            }
            return new ProposedRow(row.id(), row.layout().value(), row.contentWidth(), gadgets);
        }).toList();
        return new BoardProposal(board.details().title(), board.details().description(), rows);
    }

    /**
     * Checks the proposal against the board it is for ({@code null} for a new board) and gives every new
     * row and gadget an id, so the diff and the apply name the same things.
     *
     * @throws InvalidRequestException naming every rule broken, with JSON Pointers into the request
     */
    BoardProposal resolved(Board base) {
        List<FieldProblem> problems = new ArrayList<>();
        if (title == null || title.isBlank()) {
            problems.add(new FieldProblem("/proposal/title", "a board needs a title."));
        }
        Set<String> seen = new HashSet<>();
        List<ProposedRow> resolvedRows = new ArrayList<>();
        for (int r = 0; r < rows.size(); r++) {
            ProposedRow row = rows.get(r);
            String rowPointer = "/proposal/rows/" + r;
            RowLayout layout = RowLayout.fromValue(row.structure()).orElse(null);
            if (layout == null) {
                problems.add(new FieldProblem(rowPointer + "/structure", "'" + row.structure()
                        + "' is not a row layout."));
            }
            if (!BoardRow.isContentWidth(row.contentWidth())) {
                problems.add(new FieldProblem(rowPointer + "/contentWidth", "must be full, normal, or narrow."));
            }
            String rowId = known(row.id(), base == null ? null : base.row(row.id()).isPresent(), "row", rowPointer,
                    seen, problems);
            List<ProposedGadget> gadgets = new ArrayList<>();
            for (int g = 0; g < row.gadgets().size(); g++) {
                ProposedGadget gadget = keptAsItIs(row.gadgets().get(g), base);
                String gadgetPointer = rowPointer + "/gadgets/" + g;
                if (gadget.type() == null || gadget.type().isBlank()) {
                    problems.add(new FieldProblem(gadgetPointer + "/@type", "a gadget needs a type."));
                }
                if (layout != null && (gadget.columnOrFirst() < 0 || gadget.columnOrFirst() >= layout.columnCount())) {
                    problems.add(new FieldProblem(gadgetPointer + "/column", "a " + layout.value() + " row has columns 0 to "
                            + (layout.columnCount() - 1) + "."));
                }
                String gadgetId = known(gadget.id(), base == null ? null : base.gadget(gadget.id()).isPresent(),
                        "gadget", gadgetPointer, seen, problems);
                gadgets.add(new ProposedGadget(gadgetId, gadget.type(), gadget.title(), gadget.columnOrFirst(),
                        gadget.properties()));
            }
            resolvedRows.add(new ProposedRow(rowId, row.structure(), widthOf(row, base), gadgets));
        }
        if (!problems.isEmpty()) {
            throw new InvalidRequestException(problems);
        }
        return new BoardProposal(title, description, resolvedRows);
    }

    /**
     * A gadget on the board that the proposal names without a type or properties keeps its own
     * (INC-03b): leaving them out means "unchanged", so moving a gadget never wipes its settings.
     */
    private static ProposedGadget keptAsItIs(ProposedGadget gadget, Board base) {
        if (base == null || gadget.id() == null) {
            return gadget;
        }
        return base.gadget(gadget.id()).map(existing -> new ProposedGadget(gadget.id(),
                gadget.type() == null ? existing.type() : gadget.type(),
                gadget.title() == null ? existing.title() : gadget.title(), gadget.column(),
                gadget.properties() == null ? existing.properties() : gadget.properties())).orElse(gadget);
    }

    /** As with gadgets, a width left out means "unchanged", so a composition never resets one (INC-11b). */
    private static String widthOf(ProposedRow row, Board base) {
        return row.contentWidth() != null || base == null || row.id() == null ? row.contentWidth()
                : base.row(row.id()).map(BoardRow::contentWidth).orElse(null);
    }

    /** The id a row or gadget keeps, or a new one; an id must name something on the board, once. */
    private static String known(String id, Boolean onBoard, String what, String pointer, Set<String> seen,
            List<FieldProblem> problems) {
        if (id == null) {
            return UUID.randomUUID().toString();
        }
        if (!Boolean.TRUE.equals(onBoard)) {
            problems.add(new FieldProblem(pointer + "/id", "the board has no " + what + " '" + id
                    + "'; leave the id out for a new " + what + "."));
        } else if (!seen.add(id)) {
            problems.add(new FieldProblem(pointer + "/id", what + " '" + id + "' is proposed twice."));
        }
        return id;
    }

    /** The board's rows as this proposal lays them out. */
    List<BoardRow> boardRows() {
        return rows.stream().map(row -> new BoardRow(row.id(), RowLayout.fromValue(row.structure()).orElseThrow(),
                row.contentWidth())).toList();
    }

    /** The board's gadget instances as this proposal places them, top to bottom in each column. */
    List<GadgetInstance> gadgetInstances() {
        List<GadgetInstance> placed = new ArrayList<>();
        for (ProposedRow row : rows) {
            Map<Integer, Integer> nextInColumn = new java.util.HashMap<>();
            for (ProposedGadget gadget : row.gadgets()) {
                int column = gadget.columnOrFirst();
                int order = nextInColumn.merge(column, 1, Integer::sum) - 1;
                placed.add(new GadgetInstance(gadget.id(), gadget.type(), gadget.title(), row.id(), column, order,
                        gadget.properties()));
            }
        }
        return placed;
    }
}
