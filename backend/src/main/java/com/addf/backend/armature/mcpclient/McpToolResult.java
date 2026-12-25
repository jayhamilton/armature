package com.addf.backend.armature.mcpclient;

import java.util.List;

import tools.jackson.databind.JsonNode;

/**
 * What calling a tool answered.
 *
 * @param error whether the server marked the result {@code isError}
 * @param structured its {@code structuredContent}, or {@code null}
 * @param texts the text of each text content block, in order
 * @param content the whole {@code content} list, as JSON, for a caller that passes it on unchanged (an MCP App)
 */
public record McpToolResult(boolean error, JsonNode structured, List<String> texts, JsonNode content) {
}
