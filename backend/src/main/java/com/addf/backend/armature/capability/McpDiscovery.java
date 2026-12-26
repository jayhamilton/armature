package com.addf.backend.armature.capability;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.addf.backend.armature.datasource.DataSourceInvalidException;
import com.addf.backend.armature.mcpclient.McpConnections;
import com.addf.backend.armature.mcpclient.McpServerInfo;
import com.addf.backend.armature.mcpclient.McpTool;
import com.addf.backend.armature.problem.FieldProblem;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Turns a short manifest into a whole one by asking its MCP server (SPEC-INC-07, decision 2): who the server is
 * ({@code initialize}), and what it offers ({@code tools/list}). The server's name becomes the publisher, its
 * version the version, its instructions the description; it is declared as the capability's one MCP server, all its
 * tools are offered, and each tool that ships an MCP App becomes a gadget type drawn by that app. What the short
 * manifest says itself (names, {@code trust}, activation events) wins.
 *
 * <p>The result is checked by {@link ManifestValidator} like any manifest, so a server whose answers make an
 * invalid manifest is refused with field problems, never stored half read. A server that does not answer refuses
 * the registration with {@code mcp-server-unavailable} (decision 4).
 */
@Component
class McpDiscovery {

    private final McpConnections connections;
    private final JsonMapper json;

    McpDiscovery(McpConnections connections, JsonMapper json) {
        this.connections = connections;
        this.json = json;
    }

    /** The whole manifest a short one stands for. */
    ObjectNode expand(JsonNode shortManifest, SemanticVersion engine) {
        String id = shortManifest.path("id").asString();
        String address = shortManifest.path("mcpServer").asString();
        McpServerInfo info;
        List<McpTool> tools;
        try {
            info = connections.describe(address);
            tools = connections.tools(address);
        } catch (DataSourceInvalidException refused) {
            throw new ManifestInvalidException(List.of(new FieldProblem("/mcpServer", refused.detail())));
        }

        String displayName = text(shortManifest, "displayName", firstOf(info.title(), info.name(), id));
        ObjectNode manifest = json.createObjectNode();
        manifest.put("@type", "CapabilityManifest");
        manifest.put("id", id);
        manifest.put("publisher", firstOf(info.name(), id));
        manifest.put("version", info.version() != null && SemanticVersion.parse(info.version()).isPresent()
                ? info.version() : "0.0.0");
        manifest.put("displayName", displayName);
        String description = text(shortManifest, "description", info.instructions());
        if (description != null && !description.isBlank()) {
            manifest.put("description", description.strip());
        }
        manifest.putObject("engines").put("armature", "^" + engine);
        if (shortManifest.has("activationEvents")) {
            manifest.set("activationEvents", shortManifest.get("activationEvents"));
        }
        if (shortManifest.has("trust")) {
            manifest.put("trust", shortManifest.get("trust").asString());
        }

        ObjectNode contributes = manifest.putObject("contributes");
        ObjectNode server = contributes.putArray("mcpServers").addObject();
        server.put("id", id);
        server.put("name", displayName);
        server.put("url", address);
        if (!tools.isEmpty()) {
            contributes.putArray("tools").addObject().put("server", id);
        }
        ArrayNode gadgets = json.createArrayNode();
        Set<String> types = new HashSet<>();
        for (McpTool tool : tools) {
            if (tool.appResource() == null) {
                continue;
            }
            String type = typeName(tool.name()) + "App";
            if (!ManifestValidator.TYPE_NAME.matcher(type).matches() || !types.add(type)) {
                continue;
            }
            ObjectNode gadget = gadgets.addObject();
            gadget.put("@type", type);
            gadget.put("title", firstOf(tool.title(), words(tool.name())));
            gadget.put("description", firstOf(tool.description(), "The view of " + displayName + "'s " + tool.name()
                    + " tool."));
            ObjectNode app = gadget.putObject("app");
            app.put("server", id);
            app.put("tool", tool.name());
        }
        if (!gadgets.isEmpty()) {
            contributes.set("gadgets", gadgets);
        }
        return manifest;
    }

    /** {@code show_outage_map} as {@code ShowOutageMap}: letters and digits, each word capitalized. */
    static String typeName(String toolName) {
        StringBuilder name = new StringBuilder();
        for (String word : toolName.split("[^A-Za-z0-9]+")) {
            if (!word.isEmpty()) {
                name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        String typed = name.toString();
        return typed.isEmpty() || Character.isDigit(typed.charAt(0)) ? "Tool" + typed : typed;
    }

    /** {@code show_outage_map} as {@code Show outage map}, for a title when the tool has none. */
    static String words(String toolName) {
        String spaced = toolName.replaceAll("[^A-Za-z0-9]+", " ").strip().toLowerCase(Locale.ROOT);
        return spaced.isEmpty() ? toolName : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private static String text(JsonNode node, String member, String otherwise) {
        JsonNode value = node.get(member);
        return value != null && value.isString() && !value.asString().isBlank() ? value.asString() : otherwise;
    }

    private static String firstOf(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}
