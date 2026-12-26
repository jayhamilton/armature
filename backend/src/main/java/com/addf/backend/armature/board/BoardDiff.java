package com.addf.backend.armature.board;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What applying a proposal would change on a board, line by line (SPEC-INC-03, scope 3), so a person
 * sees exactly what an assistant's composition does before it is applied.
 *
 * <p>Rows and gadgets are matched by id. A gadget counts as moved when it changes row or column, or its
 * place among the gadgets that stay in its column changes; gadgets that only shift because another was
 * added or removed above them are not listed.
 */
final class BoardDiff {

    private BoardDiff() {
    }

    /** @param base the board as it is, or {@code null} when the proposal makes a new board */
    static List<BoardChange> between(Board base, BoardProposal proposal) {
        List<BoardChange> changes = new ArrayList<>();
        List<GadgetInstance> proposed = proposal.gadgetInstances();
        if (base == null) {
            proposal.rows().forEach(row -> changes.add(BoardChange.row("addRow", row.id(), null, row.structure())));
            proposed.forEach(gadget -> changes.add(gadgetChange("addGadget", gadget, null, placement(gadget))));
            return changes;
        }
        if (!Objects.equals(base.details().title(), proposal.title())) {
            changes.add(BoardChange.board("retitleBoard", base.details().title(), proposal.title()));
        }
        if (!Objects.equals(base.details().description(), proposal.description())) {
            changes.add(BoardChange.board("describeBoard", base.details().description(), proposal.description()));
        }
        Map<String, String> proposedRows = proposal.rows().stream()
                .collect(Collectors.toMap(BoardProposal.ProposedRow::id, BoardProposal.ProposedRow::structure));
        for (BoardRow row : base.rows()) {
            if (!proposedRows.containsKey(row.id())) {
                changes.add(BoardChange.row("removeRow", row.id(), row.layout().value(), null));
            }
        }
        for (BoardProposal.ProposedRow row : proposal.rows()) {
            base.row(row.id()).ifPresentOrElse(
                    existing -> {
                        if (!existing.layout().value().equals(row.structure())) {
                            changes.add(BoardChange.row("changeRowLayout", row.id(), existing.layout().value(),
                                    row.structure()));
                        }
                        if (!Objects.equals(existing.contentWidth(), row.contentWidth())) {
                            changes.add(BoardChange.row("changeRowWidth", row.id(), existing.contentWidth(),
                                    row.contentWidth()));
                        }
                    },
                    () -> changes.add(BoardChange.row("addRow", row.id(), null, row.structure())));
        }
        gadgetChanges(base, proposed, changes);
        return changes;
    }

    private static void gadgetChanges(Board base, List<GadgetInstance> proposed, List<BoardChange> changes) {
        Map<String, GadgetInstance> after = proposed.stream()
                .collect(Collectors.toMap(GadgetInstance::id, Function.identity()));
        Set<String> kept = base.gadgets().stream().map(GadgetInstance::id).filter(after::containsKey)
                .collect(Collectors.toSet());
        for (GadgetInstance gadget : base.gadgets()) {
            if (!after.containsKey(gadget.id())) {
                changes.add(gadgetChange("removeGadget", gadget, placement(gadget), null));
            }
        }
        for (GadgetInstance gadget : proposed) {
            GadgetInstance before = base.gadget(gadget.id()).orElse(null);
            if (before == null) {
                changes.add(gadgetChange("addGadget", gadget, null, placement(gadget)));
                continue;
            }
            boolean otherColumn = !before.rowId().equals(gadget.rowId()) || before.column() != gadget.column();
            if (otherColumn || rank(base.gadgets(), before, kept) != rank(proposed, gadget, kept)) {
                changes.add(gadgetChange("moveGadget", gadget, position(before), position(gadget)));
            }
            if (!Objects.equals(before.title(), gadget.title()) || !before.properties().equals(gadget.properties())) {
                changes.add(gadgetChange("changeGadget", gadget, contents(before), contents(gadget)));
            }
        }
    }

    /** A gadget's place among the gadgets that stay, in its own column. */
    private static int rank(List<GadgetInstance> gadgets, GadgetInstance gadget, Set<String> kept) {
        return gadgets.stream()
                .filter(other -> kept.contains(other.id()) && other.rowId().equals(gadget.rowId())
                        && other.column() == gadget.column())
                .sorted(Comparator.comparingInt(GadgetInstance::order))
                .map(GadgetInstance::id).toList().indexOf(gadget.id());
    }

    private static BoardChange gadgetChange(String op, GadgetInstance gadget, Object from, Object to) {
        return new BoardChange(op, gadget.rowId(), gadget.id(), gadget.title(), from, to);
    }

    private static Map<String, Object> placement(GadgetInstance gadget) {
        Map<String, Object> placement = new LinkedHashMap<>();
        placement.put("@type", gadget.type());
        placement.putAll(position(gadget));
        return placement;
    }

    private static Map<String, Object> position(GadgetInstance gadget) {
        Map<String, Object> position = new LinkedHashMap<>();
        position.put("row", gadget.rowId());
        position.put("column", gadget.column());
        position.put("order", gadget.order());
        return position;
    }

    private static Map<String, Object> contents(GadgetInstance gadget) {
        Map<String, Object> contents = new LinkedHashMap<>();
        contents.put("title", gadget.title());
        contents.put("properties", gadget.properties());
        return contents;
    }
}
