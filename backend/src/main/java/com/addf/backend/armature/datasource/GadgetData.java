package com.addf.backend.armature.datasource;

import java.time.Instant;

import tools.jackson.databind.JsonNode;

/**
 * A gadget's data as its data source answered it, after shaping.
 *
 * @param gadgetId the gadget instance
 * @param boardId the board it is on
 * @param source its data source
 * @param value the shaped value
 * @param fetchedAt when it was read
 */
public record GadgetData(String gadgetId, String boardId, DataSourceSpec source, JsonNode value, Instant fetchedAt) {
}
