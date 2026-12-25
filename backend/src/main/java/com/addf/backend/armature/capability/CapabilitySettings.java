package com.addf.backend.armature.capability;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;

/**
 * A capability's settings (SPEC-INC-06, 06c): the properties its manifest declares under
 * {@code contributes.configuration}, each with its default {@code value}, and the values an administrator set.
 * Settings keep the dynamic form's property shape, so every host draws them with the form it already has.
 */
final class CapabilitySettings {

    private CapabilitySettings() {
    }

    /** Every setting's value now: the administrator's, else the manifest's default. Sections hold none. */
    static Map<String, Object> effective(Capability capability) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Map<String, Object> property : properties(capability)) {
            if ("section".equals(property.get("controlType"))) {
                continue;
            }
            String key = String.valueOf(property.get("key"));
            values.put(key, capability.configuration().containsKey(key) ? capability.configuration().get(key)
                    : property.get("value"));
        }
        return values;
    }

    /** The declared properties with each {@code value} set to what it is now, ready for the dynamic form. */
    static List<Map<String, Object>> current(Capability capability) {
        Map<String, Object> values = effective(capability);
        List<Map<String, Object>> current = new ArrayList<>();
        for (Map<String, Object> property : properties(capability)) {
            Map<String, Object> copy = new LinkedHashMap<>(property);
            String key = String.valueOf(property.get("key"));
            if (values.containsKey(key)) {
                copy.put("value", values.get(key));
            }
            current.add(copy);
        }
        return current;
    }

    /**
     * The stored values after a merge patch (RFC 7396): a member sets a value, {@code null} returns it to the
     * default. Every change is checked against its property: a declared key, the property's type, and for a
     * dropdown one of its options.
     *
     * @throws InvalidRequestException listing every value that breaks a rule
     */
    static Map<String, Object> patched(Capability capability, Map<String, Object> patch) {
        Map<String, Map<String, Object>> byKey = new LinkedHashMap<>();
        properties(capability).stream().filter(property -> !"section".equals(property.get("controlType")))
                .forEach(property -> byKey.put(String.valueOf(property.get("key")), property));
        Map<String, Object> values = new LinkedHashMap<>(capability.configuration());
        List<FieldProblem> problems = new ArrayList<>();
        patch.forEach((key, value) -> {
            Map<String, Object> property = byKey.get(key);
            String pointer = "/" + ManifestValidator.escape(key);
            if (property == null) {
                problems.add(new FieldProblem(pointer, "is not a setting of this capability."));
            } else if (value == null) {
                values.remove(key);
            } else {
                String problem = problem(property, value);
                if (problem != null) {
                    problems.add(new FieldProblem(pointer, problem));
                } else {
                    values.put(key, value);
                }
            }
        });
        if (!problems.isEmpty()) {
            throw new InvalidRequestException(problems);
        }
        return values;
    }

    private static String problem(Map<String, Object> property, Object value) {
        String control = String.valueOf(property.get("controlType"));
        Object schema = property.get("schema") instanceof Map<?, ?> map ? map.get("type") : null;
        String type = schema != null ? schema.toString()
                : "checkbox".equals(control) ? "boolean" : "number".equals(control) ? "number" : "string";
        boolean fits = switch (type) {
            case "boolean" -> value instanceof Boolean;
            case "number" -> value instanceof Number;
            default -> value instanceof String;
        };
        if (!fits) {
            return "must be a " + type + ".";
        }
        if (property.get("options") instanceof List<?> options && !options.isEmpty()) {
            boolean listed = options.stream().anyMatch(option -> option instanceof Map<?, ?> each
                    && Objects.equals(String.valueOf(each.get("key")), String.valueOf(value)));
            if (!listed) {
                return "must be one of the setting's options.";
            }
        }
        if (value instanceof Number number && !Double.isFinite(new BigDecimal(number.toString()).doubleValue())) {
            return "must be a finite number.";
        }
        return null;
    }

    private static List<Map<String, Object>> properties(Capability capability) {
        CapabilityManifest.Configuration configuration = capability.manifest().contributes().configuration();
        return configuration == null ? List.of() : configuration.properties();
    }
}
