package com.addf.backend.armature.datasource;

import java.util.Iterator;
import java.util.Map;

import org.springframework.stereotype.Component;
import tools.jackson.core.JsonPointer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Turns what a source answered into what a gadget draws, the same way for every strategy
 * (SPEC-INC-04, decision 4).
 *
 * <ul>
 * <li>{@code select}: a JSON Pointer into the answer, for example {@code /0/usage}.</li>
 * <li>{@code map}: for each element of an array (or the one value), a new object whose members are
 * read by JSON Pointer, for example {@code { "name": "/usageDate", "value": "/usageCharacteristic/0/value" }}.
 * A pointer that finds nothing gives {@code null}.</li>
 * </ul>
 */
@Component
class DataShaping {

    private final JsonMapper json;

    DataShaping(JsonMapper json) {
        this.json = json;
    }

    JsonNode shape(JsonNode answer, DataSourceSpec spec) {
        JsonNode selected = spec.text("select").map(pointer -> at(answer, pointer, "/select")).orElse(answer);
        return spec.object("map").map(map -> map(selected, map)).orElse(selected);
    }

    private JsonNode map(JsonNode selected, JsonNode map) {
        if (!selected.isArray()) {
            return mapOne(selected, map);
        }
        ArrayNode rows = json.createArrayNode();
        selected.forEach(element -> rows.add(mapOne(element, map)));
        return rows;
    }

    private ObjectNode mapOne(JsonNode element, JsonNode map) {
        ObjectNode row = json.createObjectNode();
        for (Iterator<Map.Entry<String, JsonNode>> members = map.properties().iterator(); members.hasNext();) {
            Map.Entry<String, JsonNode> member = members.next();
            if (!member.getValue().isString()) {
                throw new DataSourceInvalidException("map." + member.getKey() + " is not a JSON Pointer.", "/map/"
                        + member.getKey());
            }
            JsonNode value = at(element, member.getValue().asString(), "/map/" + member.getKey());
            row.set(member.getKey(), value.isMissingNode() ? json.nullNode() : value);
        }
        return row;
    }

    private static JsonNode at(JsonNode node, String pointer, String where) {
        try {
            return node.at(JsonPointer.compile(pointer));
        } catch (IllegalArgumentException e) {
            throw new DataSourceInvalidException("'" + pointer + "' is not a JSON Pointer.", where);
        }
    }
}
