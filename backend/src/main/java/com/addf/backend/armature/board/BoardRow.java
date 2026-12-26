package com.addf.backend.armature.board;

import java.util.List;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import org.jmolecules.ddd.annotation.Entity;
import org.jmolecules.ddd.annotation.Identity;

/**
 * A row of a board: a layout that splits it into columns. Which gadget instances sit in which
 * column is recorded on each {@link GadgetInstance}, so moving a gadget changes one thing.
 *
 * @param contentWidth the row's own width, {@code full}, {@code normal}, or {@code narrow}; {@code null}
 *        for the board's (INC-11b)
 */
@Entity
public record BoardRow(@Identity String id, RowLayout layout, String contentWidth) {

    /** A row as wide as the board says. */
    public BoardRow(String id, RowLayout layout) {
        this(id, layout, null);
    }

    static boolean isContentWidth(String value) {
        return value == null || BoardDetails.CONTENT_WIDTHS.contains(value);
    }

    /** @throws InvalidRequestException naming {@code pointer}, for a width there is not */
    static String parseContentWidth(String value, String pointer) {
        if (!isContentWidth(value)) {
            throw new InvalidRequestException(List.of(new FieldProblem(pointer,
                    "must be full, normal, or narrow, or null for the board's width.")));
        }
        return value;
    }
}
