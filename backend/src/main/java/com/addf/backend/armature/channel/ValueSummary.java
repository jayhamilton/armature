package com.addf.backend.armature.channel;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

import tools.jackson.databind.JsonNode;

/**
 * A gadget's value as one line a person reads in a message (SPEC-INC-09, 09c and 09d), chosen by the value's shape:
 * a statistic's value, a series' latest point, a table's size, or else the value itself, cut short. The first shape
 * that fits wins; a channel never sees the raw value.
 */
public final class ValueSummary {

    static final int MAX = 80;

    /** One shape: when it fits, and how it reads. */
    private record Shape(Predicate<JsonNode> fits, Function<JsonNode, String> reads) {
    }

    private static final List<Shape> SHAPES = List.of(
            new Shape(value -> value.isObject() && value.has("value") && value.get("value").isValueNode(),
                    value -> value.get("value").asString("")),
            new Shape(value -> value.isArray() && !value.isEmpty() && value.get(value.size() - 1).isObject()
                    && value.get(value.size() - 1).path("value").isNumber(),
                    value -> {
                        JsonNode last = value.get(value.size() - 1);
                        String name = last.path("name").isValueNode() ? " (" + last.get("name").asString() + ")" : "";
                        return "latest " + last.get("value").asString() + name + ", " + value.size() + " points";
                    }),
            new Shape(JsonNode::isArray, value -> value.size() == 1 ? "1 row" : value.size() + " rows"),
            new Shape(JsonNode::isValueNode, value -> value.asString("")));

    private ValueSummary() {
    }

    /** The value as one line of at most {@value #MAX} characters. */
    public static String of(JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode()) {
            return "no value yet";
        }
        String line = SHAPES.stream().filter(shape -> shape.fits().test(value)).findFirst()
                .map(shape -> shape.reads().apply(value)).orElse(value.toString());
        return line.length() <= MAX ? line : line.substring(0, MAX - 1).stripTrailing() + "\u2026";
    }
}
