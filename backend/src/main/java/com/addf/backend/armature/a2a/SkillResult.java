package com.addf.backend.armature.a2a;

import java.util.List;
import java.util.Map;

/**
 * What a skill hands back: the artifacts for the task, in order, and one sentence for its final status message.
 */
public record SkillResult(List<Output> artifacts, String summary) {

    public SkillResult {
        artifacts = List.copyOf(artifacts);
    }

    /**
     * One artifact: a name a peer can look for, and either text or data (an artifact with both carries both parts).
     */
    public record Output(String name, String text, Map<String, Object> data) {

        public static Output text(String name, String text) {
            return new Output(name, text, null);
        }

        public static Output data(String name, Map<String, Object> data) {
            return new Output(name, null, data);
        }
    }
}
