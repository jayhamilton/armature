package com.addf.backend.armature.capability;

import java.util.LinkedHashMap;
import java.util.Map;

import com.addf.backend.armature.datasource.DataSourceInvalidException;
import com.addf.backend.armature.datasource.DataSourceSpec;
import com.addf.backend.armature.datasource.DataSourceStrategy;
import com.addf.backend.armature.datasource.DataSourceUnavailableException;
import com.addf.backend.armature.mcpclient.McpConnections;
import com.addf.backend.armature.mcpclient.McpServerUnavailableException;
import com.addf.backend.armature.mcpclient.McpToolResult;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code { "@type": "McpToolSource", "server": "status-map", "tool": "list_incidents", "arguments": {} }}: reads a
 * gadget's data by calling a tool of one of its capability's MCP servers (SPEC-INC-07, 07b). The answer is the
 * tool's {@code structuredContent}, or else its first text content read as JSON; shaping ({@code select},
 * {@code map}) and {@code updateMode} {@code poll} or {@code none} work as for any source.
 *
 * <h2>Pattern</h2>
 * Strategy with registry: a concrete Strategy for {@code @type} {@code McpToolSource}, the plan's third source
 * after {@code StaticJsonSource} and {@code RestSource}.
 *
 * <h2>Principle</h2>
 * Open/Closed: added without changing the registry, the gadget data service, the other strategies, or a host.
 *
 * <h2>Why here</h2>
 * The server ids it names belong to a capability's manifest, so it lives with the capabilities: a source carries
 * the capability that contributed it ({@code capability}), and that capability's manifest says where its server
 * is. The capability guard has already activated the capability by the time a read gets here.
 *
 * <h2>How to extend</h2>
 * Leave it alone for a new protocol; write a new strategy. {@code resources/updated} push would be added here,
 * with {@link #covers}, when MCP servers can tell Armature of changes.
 *
 * <h2>See also</h2>
 * {@link DataSourceStrategy}, {@code docs/help/problems/data-source-unavailable.md}.
 */
@Component
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "ConcreteStrategy", doc = "docs/patterns/strategy-registry.md")
public class McpToolSource implements DataSourceStrategy {

    /** The {@code @type} this strategy reads. */
    public static final String TYPE = "McpToolSource";

    // The repository, not the registry: the registry's activation check reads sources, so it needs this class.
    private final CapabilityRepository capabilities;
    private final McpConnections connections;
    private final JsonMapper json;

    public McpToolSource(CapabilityRepository capabilities, McpConnections connections, JsonMapper json) {
        this.capabilities = capabilities;
        this.connections = connections;
        this.json = json;
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public JsonNode fetch(DataSourceSpec spec) {
        String tool = spec.text("tool").orElseThrow(() -> new DataSourceInvalidException("an McpToolSource names its "
                + "tool.", "/tool"));
        String address = address(spec);
        McpToolResult result;
        try {
            result = connections.call(address, tool, arguments(spec));
        } catch (McpServerUnavailableException unreachable) {
            throw new DataSourceUnavailableException(unreachable.detail());
        }
        if (result.error()) {
            throw new DataSourceUnavailableException("The tool '" + tool + "' answered with an error"
                    + (result.texts().isEmpty() ? "." : ": " + result.texts().getFirst()));
        }
        if (result.structured() != null) {
            return result.structured();
        }
        if (!result.texts().isEmpty()) {
            try {
                return json.readTree(result.texts().getFirst());
            } catch (JacksonException notJson) {
                // Falls through: plain text is not data a gadget can show.
            }
        }
        throw new DataSourceUnavailableException("The tool '" + tool + "' answered no structured content and no JSON.");
    }

    /** The address of the source's server, from the manifest of the capability that contributed it. */
    private String address(DataSourceSpec spec) {
        String server = spec.text("server").orElseThrow(() -> new DataSourceInvalidException("an McpToolSource names "
                + "its MCP server.", "/server"));
        String capabilityId = spec.text(CapabilityContributions.CAPABILITY_MEMBER).orElseThrow(() ->
                new DataSourceInvalidException("an McpToolSource is contributed by a capability, whose manifest says "
                        + "where its MCP server is.", "/capability"));
        return capabilities.findById(capabilityId).flatMap(capability -> capability.manifest().contributes().mcpServer(server))
                .map(CapabilityManifest.McpServer::url)
                .orElseThrow(() -> new DataSourceInvalidException("the capability '" + capabilityId + "' declares no MCP "
                        + "server '" + server + "'.", "/server"));
    }

    private Map<String, Object> arguments(DataSourceSpec spec) {
        return spec.object("arguments").map(node -> {
            Map<String, Object> arguments = new LinkedHashMap<>();
            node.properties().forEach(member -> arguments.put(member.getKey(), json.treeToValue(member.getValue(),
                    Object.class)));
            return arguments;
        }).orElse(Map.of());
    }
}
