package com.addf.backend.armature.capability;

import java.util.LinkedHashMap;
import java.util.Map;

import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.GadgetInstance;
import tools.jackson.databind.JsonNode;

/**
 * The context a {@code gadget/header} menu item's {@code when} clause is evaluated in, and that a command's body
 * placeholders are filled from (SPEC-INC-06, 06c): {@code gadget.type} (a contributed type's own name, else the
 * component type), {@code gadget.componentType}, {@code gadget.capability}, {@code gadget.dataSource} (the data
 * view it reads, when a capability contributed it), {@code gadget.title}, {@code gadget.id}, {@code board.state},
 * {@code board.title}, and {@code data.<member>} for each plain member of the gadget's data, or of its first row
 * when the data is a list.
 */
final class GadgetContext {

    private GadgetContext() {
    }

    static Map<String, Object> of(BoardService.PlacedGadget placed, JsonNode value) {
        GadgetInstance gadget = placed.gadget();
        Map<String, Object> properties = gadget.properties() == null ? Map.of() : gadget.properties();
        Map<?, ?> library = properties.get("gadget") instanceof Map<?, ?> map ? map : Map.of();
        Map<?, ?> source = properties.get("dataSource") instanceof Map<?, ?> map ? map : Map.of();
        Map<String, Object> context = new LinkedHashMap<>();
        Object contributedType = library.get("type");
        context.put("gadget.type", contributedType == null ? gadget.type() : contributedType);
        context.put("gadget.componentType", gadget.type());
        Object capability = library.get("capability") != null ? library.get("capability")
                : source.get(CapabilityContributions.CAPABILITY_MEMBER);
        putIfPresent(context, "gadget.capability", capability);
        putIfPresent(context, "gadget.dataSource", source.get(CapabilityContributions.VIEW_MEMBER));
        putIfPresent(context, "gadget.title", gadget.title());
        putIfPresent(context, "gadget.id", gadget.id());
        context.put("board.state", placed.board().state().name());
        putIfPresent(context, "board.title", placed.board().details().title());
        JsonNode row = value != null && value.isArray() && !value.isEmpty() ? value.get(0) : value;
        if (row != null && row.isObject()) {
            for (Map.Entry<String, JsonNode> member : row.properties()) {
                JsonNode item = member.getValue();
                if (item.isString()) {
                    context.put("data." + member.getKey(), item.asString());
                } else if (item.isNumber() || item.isBoolean()) {
                    context.put("data." + member.getKey(), item.isBoolean() ? item.asBoolean() : item.numberValue());
                }
            }
        }
        return context;
    }

    private static void putIfPresent(Map<String, Object> context, String key, Object value) {
        if (value != null) {
            context.put(key, value);
        }
    }
}
