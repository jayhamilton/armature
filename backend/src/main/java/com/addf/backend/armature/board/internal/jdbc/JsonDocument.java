package com.addf.backend.armature.board.internal.jdbc;

/** A JSON value kept in a JSONB column, as text; {@link JsonbConverters} moves it in and out. */
public record JsonDocument(String json) {
}
