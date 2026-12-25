package com.addf.backend.armature.mcpclient;

import java.util.Map;

import tools.jackson.databind.JsonNode;

/**
 * One tool an MCP server lists.
 *
 * @param inputSchema the JSON Schema of its arguments
 * @param readOnly whether its annotations say {@code readOnlyHint: true}; a tool that does not say counts as one
 *        that changes things, as the MCP specification's default has it
 * @param appResource the {@code ui://} resource of its MCP App ({@code _meta.ui.resourceUri}), or {@code null}
 */
public record McpTool(String name, String title, String description, JsonNode inputSchema, boolean readOnly,
        String appResource) {

    /** The app resource a tool names in its {@code _meta}: {@code ui.resourceUri}, or the older {@code ui/resourceUri}. */
    static String appResource(Map<String, Object> meta) {
        if (meta == null) {
            return null;
        }
        Object resource = meta.get("ui") instanceof Map<?, ?> ui ? ui.get("resourceUri") : meta.get("ui/resourceUri");
        return resource instanceof String uri && uri.startsWith("ui://") ? uri : null;
    }
}
