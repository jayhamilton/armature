package com.addf.backend.armature.a2a;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;

/**
 * Reads a skill's input, the request's data part, and says plainly what is missing or of the wrong kind, since a
 * peer sees the message in its failed task.
 */
final class SkillInput {

    private final String skill;
    private final Map<String, Object> input;

    SkillInput(String skill, Map<String, Object> input) {
        this.skill = skill;
        this.input = input == null ? Map.of() : input;
    }

    String required(String name) {
        String value = optional(name);
        if (value == null || value.isBlank()) {
            throw invalid(skill + " needs '" + name + "' in its data part.");
        }
        return value;
    }

    String optional(String name) {
        Object value = input.get(name);
        if (value == null) {
            return null;
        }
        if (!(value instanceof String text)) {
            throw invalid(skill + "'s '" + name + "' must be text.");
        }
        return text;
    }

    boolean flag(String name) {
        Object value = input.get(name);
        if (value == null) {
            return false;
        }
        if (!(value instanceof Boolean flag)) {
            throw invalid(skill + "'s '" + name + "' must be true or false.");
        }
        return flag;
    }

    /** A list of objects, each a map; an absent list is empty. */
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> objects(String name) {
        Object value = input.get(name);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list) || list.stream().anyMatch(item -> !(item instanceof Map))) {
            throw invalid(skill + "'s '" + name + "' must be a list of objects.");
        }
        return (List<Map<String, Object>>) list;
    }

    private static ProblemException invalid(String detail) {
        return new ProblemException(ProblemType.INVALID_REQUEST, detail);
    }

    Map<String, Object> raw() {
        return input;
    }
}
