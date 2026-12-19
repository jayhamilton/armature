package com.addf.backend.armature.board.internal.jdbc;

import java.util.Map;

/**
 * A gadget instance's property values, as one value for the JSONB converter. A bare
 * {@code Map} would not do: Spring Data JDBC reads a {@code Map} property as a child table.
 */
public record GadgetProperties(Map<String, Object> values) {
}
