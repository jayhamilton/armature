package com.addf.backend.armature.datasource;

import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Cuts a service's answer short enough to look at (SPEC-INC-14, decision 4). */
@Component
class Shortener {

    static final int MAX_ENTRIES = 5;
    static final int MAX_TEXT = 200;

    private final JsonMapper json;

    Shortener(JsonMapper json) {
        this.json = json;
    }

    /** The start of a value, and whether anything was left out. */
    record Short(JsonNode value, boolean shortened) {
    }

    /** The value with at most {@code entries} entries in each list and {@link #MAX_TEXT} characters in each text. */
    Short shorten(JsonNode value, int entries) {
        AtomicBoolean shortened = new AtomicBoolean();
        JsonNode few = shorten(value, entries, shortened);
        return new Short(few, shortened.get());
    }

    private JsonNode shorten(JsonNode value, int entries, AtomicBoolean shortened) {
        if (value.isArray()) {
            ArrayNode few = json.createArrayNode();
            value.valueStream().limit(entries).forEach(entry -> few.add(shorten(entry, entries, shortened)));
            shortened.compareAndSet(false, value.size() > entries);
            return few;
        }
        if (value.isObject()) {
            ObjectNode copy = json.createObjectNode();
            value.properties().forEach(member -> copy.set(member.getKey(), shorten(member.getValue(), entries, shortened)));
            return copy;
        }
        if (value.isString() && value.asString().length() > MAX_TEXT) {
            shortened.set(true);
            return json.getNodeFactory().stringNode(value.asString().substring(0, MAX_TEXT) + "…");
        }
        return value;
    }
}
