package com.addf.backend.armature.stream;

import java.util.Map;

/**
 * One event on a board's stream.
 *
 * @param id increasing across the server; a client sends the last one it saw as {@code Last-Event-ID}
 * @param boardId the board it is about
 * @param name the SSE event name, for example {@code gadget.data.changed}
 * @param data the event's JSON object: what changed and the links to read it
 */
public record StreamEvent(long id, String boardId, String name, Map<String, Object> data) {
}
