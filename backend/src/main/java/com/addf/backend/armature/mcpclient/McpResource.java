package com.addf.backend.armature.mcpclient;

import tools.jackson.databind.JsonNode;

/**
 * A resource read from an MCP server, when it has text content.
 *
 * @param meta its {@code _meta}, as JSON (an MCP App keeps its content security policy in {@code ui.csp}), never
 *        {@code null}
 */
public record McpResource(String uri, String mimeType, String text, JsonNode meta) {
}
