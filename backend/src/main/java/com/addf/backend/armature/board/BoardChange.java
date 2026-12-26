package com.addf.backend.armature.board;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * One line of a composition's diff (SPEC-INC-03, scope 3): what applying it would change on the board.
 *
 * @param op {@code retitleBoard}, {@code describeBoard}, {@code addRow}, {@code changeRowLayout}, {@code changeRowWidth},
 *        {@code removeRow}, {@code addGadget}, {@code moveGadget}, {@code changeGadget}, or
 *        {@code removeGadget}
 * @param row the row it is about, or the row a gadget is in after the change (before, for a removal)
 * @param gadget the gadget it is about, if any
 * @param title the gadget's title, so a person reading the diff knows which one
 * @param from the value before ({@code null} for an addition)
 * @param to the value after ({@code null} for a removal)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BoardChange(String op, String row, String gadget, String title, Object from, Object to) {

    static BoardChange board(String op, String from, String to) {
        return new BoardChange(op, null, null, null, from, to);
    }

    static BoardChange row(String op, String row, String from, String to) {
        return new BoardChange(op, row, null, null, from, to);
    }
}
