package com.addf.backend.armature.stream;

/**
 * Someone opened a board's event stream, which every host does when it shows a server board (SPEC-INC-06,
 * 06b). A capability whose activation events include {@code onBoardOpen} activates on it.
 */
public record BoardStreamOpened(String boardId) {
}
