package com.addf.backend.armature.board.internal.jdbc;

import org.springframework.data.relational.core.mapping.Table;

/**
 * One gadget instance, in the {@code gadget_instance} table. {@code properties} is a JSONB column,
 * read and written by {@link JsonbConverters}.
 */
@Table("gadget_instance")
public record GadgetInstanceRecord(String gadgetId, String type, String title, String rowId, int columnIndex,
        int orderIndex, GadgetProperties properties) {
}
