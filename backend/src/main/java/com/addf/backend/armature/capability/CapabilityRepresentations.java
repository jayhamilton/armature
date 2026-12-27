package com.addf.backend.armature.capability;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.JsonNode;

/** How capabilities look on the wire (TMF 630: {@code id}, {@code href}, {@code @type}). */
public final class CapabilityRepresentations {

    public static final Set<String> ATTRIBUTES = Set.of("id", "href", "@type", "publisher", "version", "displayName",
            "description", "state", "failure", "trust", "activationEvents", "capabilityDependencies", "contributes", "manifest",
            "registeredAt", "lastUpdate", "_links");

    private CapabilityRepresentations() {
    }

    /**
     * @param version the manifest's semantic version
     * @param contributes how many of each contribution it has, by contribution point
     * @param failure why the last activation failed; left out unless {@code FAILED}
     * @param trust how far its MCP Apps and tools are trusted (SPEC-INC-07): untrusted, limited, or trusted
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CapabilityResource(String id, String href, @JsonProperty("@type") String type, String publisher,
            String version, String displayName, String description, String state, CapabilityFailure failure,
            String trust, List<String> activationEvents, List<String> capabilityDependencies, Map<String, Integer> contributes,
            JsonNode manifest, Instant registeredAt, Instant lastUpdate, @JsonProperty("_links") Map<String, Object> links) {
    }

    public static CapabilityResource resource(Capability capability, Map<String, Object> links) {
        CapabilityManifest manifest = capability.manifest();
        return new CapabilityResource(capability.id(), href(capability.id()), "Capability", manifest.publisher(),
                manifest.version(), manifest.displayName(), manifest.description(), capability.state().name(),
                capability.failure(), manifest.trustLevel().value(), manifest.activationEvents(), manifest.capabilityDependencies(),
                counts(manifest.contributes()), capability.document(), capability.registeredAt(), capability.lastUpdate(),
                links);
    }

    /** One count per contribution point, so a list shows what each capability adds without its whole manifest. */
    static Map<String, Integer> counts(CapabilityManifest.Contributes contributes) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("endpoints", contributes.endpoints().size());
        counts.put("mcpServers", contributes.mcpServers().size());
        counts.put("agents", contributes.agents().size());
        counts.put("dataSources", contributes.dataSources().size());
        counts.put("gadgets", contributes.gadgets().size());
        counts.put("commands", contributes.commands().size());
        counts.put("menus", contributes.menus().values().stream().mapToInt(List::size).sum());
        counts.put("skills", contributes.skills().size());
        counts.put("configuration", contributes.configuration() == null ? 0 : contributes.configuration().properties().size());
        counts.put("help", contributes.help().size());
        return counts;
    }

    public static String href(String capabilityId) {
        return "/capability/" + capabilityId;
    }
}
