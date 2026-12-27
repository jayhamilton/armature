package com.addf.backend.armature.datasource;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/** What an endpoint answered when it was tested (SPEC-INC-14, 14a). */
@Schema(description = "What an endpoint answered when it was tested.")
public record EndpointTest(
        @JsonProperty("@type") String type,
        @Schema(description = "How long the endpoint took, in milliseconds.") long milliseconds,
        @Schema(description = "The answer, with long lists and texts cut short.", type = "object") JsonNode value,
        @Schema(description = "Whether anything was cut from the answer.") boolean shortened) {
}
