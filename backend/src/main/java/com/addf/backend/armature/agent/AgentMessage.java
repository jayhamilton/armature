package com.addf.backend.armature.agent;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "An earlier message of the conversation, so \"put that in the text gadget\" has a \"that\".")
public record AgentMessage(
        @Schema(description = "Who said it.", allowableValues = {"user", "assistant"}) String role,
        @Schema(description = "What was said.", example = "Describe what is on this board") String text
) {
}
