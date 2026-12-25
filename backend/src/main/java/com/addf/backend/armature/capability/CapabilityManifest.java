package com.addf.backend.armature.capability;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jmolecules.ddd.annotation.ValueObject;
import tools.jackson.databind.JsonNode;

/**
 * A capability's manifest, version 1 (SPEC-INC-06, "The manifest"; schema
 * {@code contracts/capabilities/capability-manifest.v1.schema.json}): who it is, which Armature it works
 * with, when it activates, and what it contributes. Read only after {@link ManifestValidator} has passed
 * the JSON it came from, so every required member is here.
 *
 * @param engines the contract versions it works with: {@code engines.armature} is a semver range
 * @param activationEvents when to activate it ahead of use, such as {@code onBoardOpen} or {@code onAsk:fiber}
 * @param capabilityDependencies capabilities that must be active before it is
 */
@ValueObject
@JsonIgnoreProperties(ignoreUnknown = true)
public record CapabilityManifest(String id, String publisher, String version, String displayName, String description,
        Engines engines, List<String> activationEvents, List<String> capabilityDependencies, Contributes contributes) {

    public CapabilityManifest {
        activationEvents = activationEvents == null ? List.of() : List.copyOf(activationEvents);
        capabilityDependencies = capabilityDependencies == null ? List.of() : List.copyOf(capabilityDependencies);
        contributes = contributes == null ? Contributes.NONE : contributes;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Engines(String armature) {
    }

    /** Every contribution point (decision 2): the plan's, plus {@code endpoints}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Contributes(List<Endpoint> endpoints, List<DataSource> dataSources, List<Gadget> gadgets,
            List<Command> commands, Map<String, List<MenuItem>> menus, Configuration configuration, List<Help> help) {

        static final Contributes NONE = new Contributes(null, null, null, null, null, null, null);

        public Contributes {
            endpoints = endpoints == null ? List.of() : List.copyOf(endpoints);
            dataSources = dataSources == null ? List.of() : List.copyOf(dataSources);
            gadgets = gadgets == null ? List.of() : List.copyOf(gadgets);
            commands = commands == null ? List.of() : List.copyOf(commands);
            menus = menus == null ? Map.of() : Map.copyOf(menus);
            help = help == null ? List.of() : List.copyOf(help);
        }
    }

    /** Where the service answers; {@code health} is a path read when the capability activates. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Endpoint(String id, String name, String address, String description, String health) {
    }

    /** A data view (SPEC-INC-05, decision 2) with its source nested, exactly as a gadget stores a source. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DataSource(String id, String title, String description, String gadgetType,
            Map<String, Object> values, Map<String, Object> source) {
    }

    /** A gadget type drawn by a built in element ({@code @baseType}) with its own defaults (decision 10). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Gadget(@JsonProperty("@type") String type, @JsonProperty("@baseType") String baseType, String title,
            String subtitle, String description, List<String> semanticTypes, String dataSource,
            Map<String, Object> values, String help, String icon) {
    }

    /** An action in the service, sent as one HTTP request to one of the capability's endpoints. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Command(String command, String title, Request request) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Request(String method, String endpoint, String path, JsonNode body) {
    }

    /** A command placed at a menu location, shown only while {@code when} holds. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MenuItem(String command, String when, String group) {
    }

    /** Settings, as properties in the dynamic form's own shape so every host can draw them. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Configuration(String title, List<Map<String, Object>> properties) {

        public Configuration {
            properties = properties == null ? List.of() : List.copyOf(properties);
        }
    }

    /** A help page; registered manifests carry {@code markdown}, folders may give a {@code path} (decision 12). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Help(String slug, String title, String markdown) {
    }
}
