package com.addf.backend.armature.capability;

import java.math.BigDecimal;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * Fills a command's request body (SPEC-INC-06, 06c): in every text, {@code ${key}} becomes the context's value
 * for {@code key}, such as {@code ${data.value}}, {@code ${gadget.title}}, or {@code ${config.hosting.ticketSeverity}}.
 * A text that is a placeholder and nothing else takes the value as it is, number or boolean included; a key the
 * context does not have becomes empty text. Nothing else in the body changes.
 */
final class CommandTemplate {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Za-z0-9_.]+)}");
    private static final JsonNodeFactory NODES = JsonNodeFactory.instance;

    private CommandTemplate() {
    }

    static JsonNode fill(JsonNode body, Map<String, Object> context) {
        if (body == null) {
            return NODES.objectNode();
        }
        if (body.isString()) {
            return text(body.asString(), context);
        }
        if (body.isObject()) {
            ObjectNode filled = NODES.objectNode();
            body.properties().forEach(member -> filled.set(member.getKey(), fill(member.getValue(), context)));
            return filled;
        }
        if (body.isArray()) {
            ArrayNode filled = NODES.arrayNode();
            body.forEach(item -> filled.add(fill(item, context)));
            return filled;
        }
        return body;
    }

    private static JsonNode text(String text, Map<String, Object> context) {
        Matcher whole = PLACEHOLDER.matcher(text);
        if (whole.matches()) {
            Object value = context.get(whole.group(1));
            if (value instanceof Boolean flag) {
                return NODES.booleanNode(flag);
            }
            if (value instanceof Number number) {
                return NODES.numberNode(new BigDecimal(number.toString()));
            }
            return NODES.stringNode(value == null ? "" : value.toString());
        }
        Matcher each = PLACEHOLDER.matcher(text);
        StringBuilder filled = new StringBuilder();
        while (each.find()) {
            Object value = context.get(each.group(1));
            each.appendReplacement(filled, Matcher.quoteReplacement(value == null ? "" : value.toString()));
        }
        each.appendTail(filled);
        return NODES.stringNode(filled.toString());
    }
}
