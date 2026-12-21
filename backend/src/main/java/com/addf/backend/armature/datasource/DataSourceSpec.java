package com.addf.backend.armature.datasource;

import java.util.Optional;

import tools.jackson.databind.JsonNode;

/**
 * A data source as a gadget stores it in {@code properties.dataSource}: a JSON object with an
 * {@code @type} that names the {@link DataSourceStrategy} to use (SPEC-INC-04, decision 2). The
 * members every source shares have accessors here; a strategy reads its own members from
 * {@link #json()}.
 *
 * @param json the data source object, exactly as stored
 */
public record DataSourceSpec(JsonNode json) {

    /** The shortest poll interval, so a source is never asked more often than every 5 seconds. */
    public static final int MIN_POLL_SECONDS = 5;

    /** How often a polled source is read when its data source does not say. */
    public static final int DEFAULT_POLL_SECONDS = 60;

    public DataSourceSpec {
        if (json == null || !json.isObject()) {
            throw new DataSourceInvalidException("a data source is a JSON object with an @type.", "");
        }
    }

    /** The {@code @type}, for example {@code RestSource}. */
    public String type() {
        return text("@type").orElseThrow(() -> new DataSourceInvalidException("the data source has no @type.", "/@type"));
    }

    /** How the source reports changes; {@code none} when it does not say. */
    public UpdateMode updateMode() {
        return UpdateMode.parse(text("updateMode").orElse(null));
    }

    /** Seconds between polls: {@code pollSeconds}, at least {@link #MIN_POLL_SECONDS}. */
    public int pollSeconds() {
        JsonNode value = json.get("pollSeconds");
        int seconds = value != null && value.isNumber() ? value.asInt() : DEFAULT_POLL_SECONDS;
        return Math.max(MIN_POLL_SECONDS, seconds);
    }

    /** A string member, when present and not blank. */
    public Optional<String> text(String name) {
        JsonNode value = json.get(name);
        return value != null && value.isString() && !value.asString().isBlank() ? Optional.of(value.asString())
                : Optional.empty();
    }

    /** A member that is a JSON object, for example {@code map}. */
    public Optional<JsonNode> object(String name) {
        JsonNode value = json.get(name);
        return value != null && value.isObject() ? Optional.of(value) : Optional.empty();
    }
}
