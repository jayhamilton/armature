package com.addf.backend.armature.capability;

import java.util.LinkedHashMap;
import java.util.Map;

import com.addf.backend.armature.a2aclient.A2aPeers;
import com.addf.backend.armature.a2aclient.PeerReply;
import com.addf.backend.armature.datasource.DataSourceInvalidException;
import com.addf.backend.armature.datasource.DataSourceSpec;
import com.addf.backend.armature.datasource.DataSourceStrategy;
import com.addf.backend.armature.datasource.DataSourceUnavailableException;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code { "@type": "A2aSkillSource", "agent": "support-engineers", "skill": "engineer-availability", "input": {} }}: reads a
 * gadget's data by asking a peer agent of its capability for a skill (SPEC-INC-08, 08d). The answer is the first data
 * part of the task's artifacts; a task that does not complete is {@code data-source-unavailable}, with the peer's own
 * words. Shaping ({@code select}, {@code map}) and {@code updateMode} {@code poll} or {@code none} work as for any
 * source.
 *
 * <h2>Pattern</h2>
 * Strategy with registry: a concrete Strategy for {@code @type} {@code A2aSkillSource}, the plan's fourth source after
 * {@code StaticJsonSource}, {@code RestSource}, and {@code McpToolSource}.
 *
 * <h2>Principle</h2>
 * Open/Closed: added without changing the registry, the gadget data service, the other strategies, or a host.
 *
 * <h2>Why here</h2>
 * The agent ids it names belong to a capability's manifest, as {@link McpToolSource}'s servers do, so it lives with
 * the capabilities; the A2A protocol itself stays in the {@code a2aclient} module.
 *
 * <h2>How to extend</h2>
 * Leave it alone for a new protocol; write a new strategy. A peer that needs credentials gets them in
 * {@code A2aPeers}, not here.
 *
 * <h2>See also</h2>
 * {@code DataSourceStrategy}, {@code docs/help/problems/data-source-unavailable.md}.
 */
@Component
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "ConcreteStrategy", doc = "docs/patterns/strategy-registry.md")
public class A2aSkillSource implements DataSourceStrategy {

    /** The {@code @type} this strategy reads. */
    public static final String TYPE = "A2aSkillSource";

    // The repository, not the registry, for the same reason as McpToolSource: the registry's check reads sources.
    private final CapabilityRepository capabilities;
    private final A2aPeers peers;
    private final JsonMapper json;

    public A2aSkillSource(CapabilityRepository capabilities, A2aPeers peers, JsonMapper json) {
        this.capabilities = capabilities;
        this.peers = peers;
        this.json = json;
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public JsonNode fetch(DataSourceSpec spec) {
        String skill = spec.text("skill").orElseThrow(() -> new DataSourceInvalidException("an A2aSkillSource names "
                + "the skill to ask for.", "/skill"));
        PeerReply reply = peers.send(card(spec), skill, input(spec));
        if (!"completed".equals(reply.state())) {
            throw new DataSourceUnavailableException("The peer agent's '" + skill + "' task ended " + reply.state()
                    + (reply.text() == null ? "." : ": " + reply.text()));
        }
        if (reply.data() == null) {
            throw new DataSourceUnavailableException("The peer agent's '" + skill + "' task completed with no data.");
        }
        return reply.data();
    }

    /** The card address of the source's agent, from the manifest of the capability that contributed it. */
    private String card(DataSourceSpec spec) {
        String agent = spec.text("agent").orElseThrow(() -> new DataSourceInvalidException("an A2aSkillSource names "
                + "its peer agent.", "/agent"));
        String capabilityId = spec.text(CapabilityContributions.CAPABILITY_MEMBER).orElseThrow(() ->
                new DataSourceInvalidException("an A2aSkillSource is contributed by a capability, whose manifest says "
                        + "where its peer agent is.", "/capability"));
        return capabilities.findById(capabilityId).flatMap(capability -> capability.manifest().contributes().agent(agent))
                .map(CapabilityManifest.Agent::card)
                .orElseThrow(() -> new DataSourceInvalidException("the capability '" + capabilityId + "' declares no "
                        + "peer agent '" + agent + "'.", "/agent"));
    }

    private Map<String, Object> input(DataSourceSpec spec) {
        return spec.object("input").map(node -> {
            Map<String, Object> input = new LinkedHashMap<>();
            node.properties().forEach(member -> input.put(member.getKey(), json.treeToValue(member.getValue(),
                    Object.class)));
            return input;
        }).orElse(Map.of());
    }
}
