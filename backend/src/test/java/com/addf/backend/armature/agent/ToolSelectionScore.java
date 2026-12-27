package com.addf.backend.armature.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import tools.jackson.databind.JsonNode;

/**
 * How one run of a prompt in {@code agent/tool-selection/prompts.json} is scored. A prompt is written one of two ways:
 * {@code expected} lists, per tool set, every set of tools a right answer may call (SPEC-INC-03, decision 10);
 * {@code steps} lists what must be read, each step with its alternatives, for questions about service data
 * (SPEC-INC-13, 13b). A call is written as the tool's name, or {@code answer_with_gadget:<view>}.
 *
 * @param achievable whether the tool set has a right answer at all
 * @param right whether the tools called were right
 * @param complete whether the reply also holds every fact the prompt's {@code says} lists; same as right without one
 */
record ToolSelectionScore(boolean achievable, boolean right, boolean complete) {

    static ToolSelectionScore of(JsonNode prompt, String expectedKey, List<String> calls, String reply) {
        boolean right;
        if (prompt.has("steps")) {
            right = followed(prompt, calls);
        } else {
            JsonNode expected = prompt.at("/expected/" + expectedKey);
            if (expected.isNull()) {
                return new ToolSelectionScore(false, false, false);
            }
            Set<String> tools = new TreeSet<>(calls.stream().map(ToolSelectionScore::tool).toList());
            right = false;
            for (JsonNode option : expected) {
                right |= new TreeSet<>(strings(option)).equals(tools);
            }
        }
        return new ToolSelectionScore(true, right, right && says(prompt.path("says"), reply));
    }

    /** Every step was taken, and nothing was called that is neither a step nor in {@code allow}. */
    private static boolean followed(JsonNode prompt, List<String> calls) {
        List<String> known = new ArrayList<>(strings(prompt.path("allow")));
        for (JsonNode step : prompt.get("steps")) {
            List<String> alternatives = strings(step);
            if (calls.stream().noneMatch(call -> matches(call, alternatives))) {
                return false;
            }
            known.addAll(alternatives);
        }
        return calls.stream().allMatch(call -> matches(call, known));
    }

    private static boolean matches(String call, List<String> names) {
        return names.contains(call) || names.contains(tool(call));
    }

    private static boolean says(JsonNode facts, String reply) {
        String said = reply.toLowerCase(Locale.ROOT);
        for (JsonNode fact : facts) {
            if (strings(fact).stream().noneMatch(words -> said.contains(words.toLowerCase(Locale.ROOT)))) {
                return false;
            }
        }
        return true;
    }

    static String tool(String call) {
        int colon = call.indexOf(':');
        return colon < 0 ? call : call.substring(0, colon);
    }

    static List<String> strings(JsonNode list) {
        List<String> values = new ArrayList<>();
        list.forEach(value -> values.add(value.asString()));
        return values;
    }
}
