package com.addf.backend.armature.capability;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.a2aclient.A2aPeers;
import com.addf.backend.armature.datasource.DataSourceRegistry;
import com.addf.backend.armature.datasource.DataSourceSpec;
import com.addf.backend.armature.mcpclient.McpConnections;
import com.addf.backend.armature.problem.ProblemException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * What activating a capability proves (SPEC-INC-06, 06b, decision 7): each endpoint that names a
 * {@code health} path answers it, read exactly as a {@code RestSource} would read it (the same endpoint, the
 * same address allow list), so a capability whose service is down fails once, at activation, rather than in
 * every gadget. Since SPEC-INC-07 each MCP server the capability declares must also answer {@code initialize}.
 * Dependencies are the registry's to activate first.
 */
@Component
class ActivationCheck {

    private final DataSourceRegistry sources;
    private final JsonMapper json;
    private final McpConnections mcp;
    private final A2aPeers peers;

    ActivationCheck(DataSourceRegistry sources, JsonMapper json, McpConnections mcp, A2aPeers peers) {
        this.sources = sources;
        this.json = json;
        this.mcp = mcp;
        this.peers = peers;
    }

    /** Why one of the capability's peer agents is not answering, or empty when they all answer (SPEC-INC-08, 08d). */
    Optional<CapabilityFailure> agents(CapabilityManifest manifest) {
        for (CapabilityManifest.Agent agent : manifest.contributes().agents()) {
            try {
                peers.card(agent.card());
            } catch (ProblemException failed) {
                return Optional.of(new CapabilityFailure(failed.type().slug(), failed.type().title(),
                        "The peer agent '" + agent.id() + "' did not answer: " + failed.detail()));
            }
        }
        return Optional.empty();
    }

    /** Why one of the capability's MCP servers is not answering, or empty when they all answer (SPEC-INC-07, 07a). */
    Optional<CapabilityFailure> mcpServers(CapabilityManifest manifest) {
        for (CapabilityManifest.McpServer server : manifest.contributes().mcpServers()) {
            try {
                mcp.describe(server.url());
            } catch (ProblemException failed) {
                return Optional.of(new CapabilityFailure(failed.type().slug(), failed.type().title(),
                        "The MCP server '" + server.id() + "' did not answer: " + failed.detail()));
            }
        }
        return Optional.empty();
    }

    /** Why the capability's endpoints are not working, or empty when they are. */
    Optional<CapabilityFailure> endpoints(CapabilityManifest manifest) {
        for (CapabilityManifest.Endpoint endpoint : manifest.contributes().endpoints()) {
            if (endpoint.health() == null) {
                continue;
            }
            Map<String, Object> source = new LinkedHashMap<>();
            source.put("@type", "RestSource");
            source.put("endpoint", Map.of("id", endpoint.id()));
            source.put("path", endpoint.health());
            DataSourceSpec spec = new DataSourceSpec(json.valueToTree(source));
            try {
                sources.strategyFor(spec).fetch(spec);
            } catch (ProblemException failed) {
                return Optional.of(new CapabilityFailure(failed.type().slug(), failed.type().title(),
                        "The endpoint '" + endpoint.id() + "' did not answer its health check: " + failed.detail()));
            }
        }
        return Optional.empty();
    }
}
