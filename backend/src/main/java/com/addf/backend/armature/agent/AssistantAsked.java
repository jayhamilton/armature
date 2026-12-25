package com.addf.backend.armature.agent;

/**
 * Someone asked the assistant something (SPEC-INC-06, 06b): published when a chat turn starts, so a capability
 * whose activation events include {@code onAsk} or {@code onAsk:<word>} activates before the model looks for
 * data. Carries the question only.
 */
public record AssistantAsked(String question) {
}
