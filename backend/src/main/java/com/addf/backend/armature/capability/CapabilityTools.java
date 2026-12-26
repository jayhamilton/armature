package com.addf.backend.armature.capability;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.agent.ContributedToolProvider;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.mcpclient.McpConnections;
import com.addf.backend.armature.mcpclient.McpTool;
import com.addf.backend.armature.mcpclient.McpToolResult;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import com.addf.backend.armature.problem.ProblemException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The MCP tools capabilities offer (SPEC-INC-07, 07b, decision 6): for each live capability's
 * {@code contributes.tools} filter, the server's tools as it lists them now, each named {@code <prefix>_<tool>},
 * those the filter lets through, and of those only the read only ones unless the capability is {@code trusted}.
 * The assistant gets them as tool callbacks for the turn ({@link ContributedToolProvider}); {@code GET
 * /capability/{id}/tool} shows every tool with whether it is offered and why not.
 *
 * <h2>Pattern</h2>
 * Adapter: MCP tools adapted to Spring AI's {@link ToolCallback}, behind a port the agent module owns.
 *
 * <h2>Principle</h2>
 * Dependency inversion: the agent asks {@link ContributedToolProvider} for extra tools and knows nothing of
 * capabilities or MCP.
 *
 * <h2>Why here</h2>
 * Which tools are offered is a capability's decision (its filter and its trust level), so the filtering lives with
 * the capabilities; the tool list is read from the server each time, so a tool the server adds is offered without
 * registering the capability again.
 *
 * <h2>How to extend</h2>
 * Another source of tools (an A2A agent's skills, INC-08) is another {@link ContributedToolProvider}.
 *
 * <h2>See also</h2>
 * {@code docs/extension/manifest-reference.md} ({@code contributes.tools}), ADR-0026.
 */
@Component
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.DEPENDENCY_INVERSION, note = "Implements the agent module's ContributedToolProvider.")
public class CapabilityTools implements ContributedToolProvider {

    private static final Logger log = LoggerFactory.getLogger(CapabilityTools.class);
    private static final int MAX_NAME = 64;

    private final CapabilityRegistry registry;
    private final McpConnections connections;
    private final JsonMapper json;

    public CapabilityTools(CapabilityRegistry registry, McpConnections connections, JsonMapper json) {
        this.registry = registry;
        this.connections = connections;
        this.json = json;
    }

    /**
     * One tool of one of a capability's MCP servers, as offered or not.
     *
     * @param name what the assistant calls it: the filter's prefix, {@code _}, and the tool's name
     * @param offered whether the assistant is offered it
     * @param why why it is not offered, or {@code null}
     */
    public record OfferedTool(String capability, String server, McpTool tool, String name, boolean offered, String why) {
    }

    /** Every tool of every MCP server the capability declares, as its servers list them now. */
    public List<OfferedTool> listed(Capability capability) {
        CapabilityManifest manifest = capability.manifest();
        List<OfferedTool> tools = new ArrayList<>();
        for (CapabilityManifest.McpServer server : manifest.contributes().mcpServers()) {
            List<CapabilityManifest.ToolFilter> filters = manifest.contributes().tools().stream()
                    .filter(filter -> filter.server().equals(server.id())).toList();
            for (McpTool tool : connections.tools(server.url())) {
                tools.add(offered(capability, server, filters, tool));
            }
        }
        return tools;
    }

    @Override
    public List<ToolCallback> tools(Actor actor) {
        if (actor == null) {
            return List.of();
        }
        List<ToolCallback> callbacks = new ArrayList<>();
        for (Capability capability : registry.capabilities()) {
            if (!capability.contributes() || capability.manifest().contributes().tools().isEmpty()) {
                continue;
            }
            try {
                listed(capability).stream().filter(OfferedTool::offered)
                        .forEach(tool -> callbacks.add(new McpToolCallback(capability, tool)));
            } catch (ProblemException unreachable) {
                // One service being down leaves the assistant with every other tool.
                log.warn("The tools of capability {} are left out of this turn: {}", capability.id(), unreachable.detail());
            }
        }
        return callbacks;
    }

    /** The name a filter gives a tool: its prefix (the capability id with {@code -} as {@code _} by default). */
    static String name(String capabilityId, CapabilityManifest.ToolFilter filter, String tool) {
        String name = (filter.effectivePrefix(capabilityId) + "_" + tool).replaceAll("[^A-Za-z0-9_-]", "_");
        return name.length() > MAX_NAME ? name.substring(0, MAX_NAME) : name;
    }

    private static OfferedTool offered(Capability capability, CapabilityManifest.McpServer server,
            List<CapabilityManifest.ToolFilter> filters, McpTool tool) {
        Optional<CapabilityManifest.ToolFilter> filter = filters.stream().filter(each -> each.includes(tool.name()))
                .findFirst();
        String name = name(capability.id(), filter.orElse(filters.isEmpty()
                ? new CapabilityManifest.ToolFilter(server.id(), null, null, null) : filters.getFirst()), tool.name());
        String why = null;
        if (filters.isEmpty()) {
            why = "The manifest offers no tools of this server (contributes.tools).";
        } else if (filter.isEmpty()) {
            why = "The manifest's tools filter leaves it out.";
        } else if (!tool.readOnly() && !capability.manifest().trustLevel().atLeast(Trust.TRUSTED)) {
            why = "It changes things, and only a trusted capability's tools that change things are offered.";
        }
        return new OfferedTool(capability.id(), server.id(), tool, name, why == null, why);
    }

    /** One MCP tool as the assistant sees it; calling it activates the capability first. */
    private final class McpToolCallback implements ToolCallback {

        private final Capability capability;
        private final OfferedTool tool;
        private final ToolDefinition definition;

        McpToolCallback(Capability capability, OfferedTool tool) {
            this.capability = capability;
            this.tool = tool;
            String description = tool.tool().description() != null ? tool.tool().description()
                    : tool.tool().title() != null ? tool.tool().title() : tool.tool().name();
            this.definition = ToolDefinition.builder().name(tool.name())
                    .description(description + " (from " + capability.manifest().displayName() + ")")
                    .inputSchema(json.writeValueAsString(tool.tool().inputSchema())).build();
        }

        @Override
        public ToolDefinition getToolDefinition() {
            return definition;
        }

        @Override
        public String call(String toolInput) {
            try {
                Capability activated = registry.activateIfInactive(capability.id());
                if (!activated.contributes()) {
                    return "The service " + capability.manifest().displayName() + " is not available now.";
                }
                String address = activated.manifest().contributes().mcpServer(tool.server())
                        .map(CapabilityManifest.McpServer::url).orElseThrow();
                McpToolResult result = connections.call(address, tool.tool().name(), arguments(toolInput));
                if (result.error()) {
                    return "The tool answered with an error: " + String.join(" ", result.texts());
                }
                return result.structured() != null ? json.writeValueAsString(result.structured())
                        : String.join("\n", result.texts());
            } catch (ProblemException failed) {
                return "The tool could not be run: " + failed.detail();
            }
        }

        private Map<String, Object> arguments(String toolInput) {
            if (toolInput == null || toolInput.isBlank()) {
                return Map.of();
            }
            try {
                JsonNode input = json.readTree(toolInput);
                Map<String, Object> arguments = new LinkedHashMap<>();
                if (input.isObject()) {
                    input.properties().forEach(member -> arguments.put(member.getKey(),
                            json.treeToValue(member.getValue(), Object.class)));
                }
                return arguments;
            } catch (JacksonException notJson) {
                return Map.of();
            }
        }

        @Override
        public String toString() {
            return "McpToolCallback[" + tool.name() + "]";
        }
    }
}
