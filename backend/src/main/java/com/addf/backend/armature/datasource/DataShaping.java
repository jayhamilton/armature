package com.addf.backend.armature.datasource;

import java.math.BigDecimal;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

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
 * <li>{@code summarize} (SPEC-INC-14, 14b), instead of {@code map}: how many rows there are ({@code measure}
 * {@code count}) or the total of a number in them ({@code sum}, {@code of} a JSON Pointer). With {@code by}, a JSON
 * Pointer, one {@code { "name", "value" }} for each different value it finds, in the order they first appear.</li>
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
        Optional<JsonNode> summarize = spec.object("summarize");
        if (summarize.isPresent()) {
            return summarize(selected, summarize.get());
        }
        return spec.object("map").map(map -> map(selected, map)).orElse(selected);
    }

    private JsonNode summarize(JsonNode selected, JsonNode summarize) {
        if (!selected.isArray()) {
            throw new DataSourceInvalidException("there is no list of rows to count or add up there.", "/select");
        }
        Function<JsonNode, BigDecimal> measure = measure(summarize);
        String by = text(summarize, "by");
        if (by == null) {
            return number(selected.valueStream().map(measure).reduce(BigDecimal.ZERO, BigDecimal::add));
        }
        Map<String, BigDecimal> groups = new LinkedHashMap<>();
        selected.forEach(row -> groups.merge(label(at(row, by, "/summarize/by")), measure.apply(row), BigDecimal::add));
        ArrayNode rows = json.createArrayNode();
        groups.forEach((name, value) -> rows.addObject().put("name", name).set("value", number(value)));
        return rows;
    }

    private static Function<JsonNode, BigDecimal> measure(JsonNode summarize) {
        String measure = text(summarize, "measure");
        if ("count".equals(measure)) {
            return row -> BigDecimal.ONE;
        }
        String of = text(summarize, "of");
        if (!"sum".equals(measure) || of == null) {
            throw new DataSourceInvalidException("summarize has a measure, count or sum, and sum says of which number.",
                    "/summarize/measure");
        }
        return row -> amount(at(row, of, "/summarize/of"));
    }

    /** A number, or a text that is one, as many services send amounts; anything else adds nothing. */
    private static BigDecimal amount(JsonNode value) {
        if (value.isNumber()) {
            return value.decimalValue();
        }
        try {
            return value.isString() ? new BigDecimal(value.asString().strip()) : BigDecimal.ZERO;
        } catch (NumberFormatException notANumber) {
            return BigDecimal.ZERO;
        }
    }

    private static String label(JsonNode value) {
        if (value.isMissingNode() || value.isNull() || value.isString() && value.asString().isBlank()) {
            return "(none)";
        }
        return value.isValueNode() ? value.asString() : value.toString();
    }

    private JsonNode number(BigDecimal value) {
        BigDecimal plain = value.stripTrailingZeros();
        return plain.scale() <= 0 && plain.precision() - plain.scale() <= 18
                ? json.getNodeFactory().numberNode(plain.longValueExact())
                : json.getNodeFactory().numberNode(plain);
    }

    private static String text(JsonNode node, String name) {
        JsonNode value = node.get(name);
        return value != null && value.isString() ? value.asString() : null;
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
