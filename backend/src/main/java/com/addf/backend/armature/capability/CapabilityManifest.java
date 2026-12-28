package com.addf.backend.armature.capability;

import java.util.List;
import java.util.Map;
import java.util.Optional;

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
 * @param activationEvents when to activate it ahead of use, such as {@code onBoardOpen} or {@code onAsk:hosting}
 * @param capabilityDependencies capabilities that must be active before it is
 */
@ValueObject
@JsonIgnoreProperties(ignoreUnknown = true)
public record CapabilityManifest(String id, String publisher, String version, String displayName, String description,
        Engines engines, List<String> activationEvents, List<String> capabilityDependencies, String trust,
        Contributes contributes) {

    public CapabilityManifest {
        activationEvents = activationEvents == null ? List.of() : List.copyOf(activationEvents);
        capabilityDependencies = capabilityDependencies == null ? List.of() : List.copyOf(capabilityDependencies);
        contributes = contributes == null ? Contributes.NONE : contributes;
    }

    /** How far the capability's MCP Apps and tools are trusted (SPEC-INC-07, decision 3); {@code untrusted} unless it says. */
    public Trust trustLevel() {
        return Trust.parse(trust).orElse(Trust.UNTRUSTED);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Engines(String armature) {
    }

    /**
     * Every contribution point (decision 2): the plan's, plus {@code endpoints}, since SPEC-INC-07 the MCP
     * servers it reaches and the tools it offers from them, since SPEC-INC-08 the peer agents it reaches, and since
     * SPEC-INC-09 the events its service sends, and since SPEC-INC-13 the skills it teaches the assistant.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Contributes(List<Endpoint> endpoints, List<McpServer> mcpServers, List<ToolFilter> tools,
            List<Agent> agents, List<DataSource> dataSources, List<Gadget> gadgets, List<Command> commands, Map<String, List<MenuItem>> menus,
            Configuration configuration, List<Help> help, List<Event> events, List<Skill> skills) {

        static final Contributes NONE = new Contributes(null, null, null, null, null, null, null, null, null, null, null,
                null);

        public Contributes {
            endpoints = endpoints == null ? List.of() : List.copyOf(endpoints);
            mcpServers = mcpServers == null ? List.of() : List.copyOf(mcpServers);
            tools = tools == null ? List.of() : List.copyOf(tools);
            agents = agents == null ? List.of() : List.copyOf(agents);
            dataSources = dataSources == null ? List.of() : List.copyOf(dataSources);
            gadgets = gadgets == null ? List.of() : List.copyOf(gadgets);
            commands = commands == null ? List.of() : List.copyOf(commands);
            menus = menus == null ? Map.of() : Map.copyOf(menus);
            help = help == null ? List.of() : List.copyOf(help);
            events = events == null ? List.of() : List.copyOf(events);
            skills = skills == null ? List.of() : List.copyOf(skills);
        }

        /** The event this manifest declares with that type. */
        public Optional<Event> event(String type) {
            return events.stream().filter(event -> event.type().equals(type)).findFirst();
        }

        /** The endpoint this manifest declares with that id. */
        public Optional<Endpoint> endpoint(String id) {
            return endpoints.stream().filter(endpoint -> endpoint.id().equals(id)).findFirst();
        }

        /** The MCP server this manifest declares with that id. */
        public Optional<McpServer> mcpServer(String id) {
            return mcpServers.stream().filter(server -> server.id().equals(id)).findFirst();
        }

        /** The peer agent this manifest declares with that id. */
        public Optional<Agent> agent(String id) {
            return agents.stream().filter(agent -> agent.id().equals(id)).findFirst();
        }
    }

    /**
     * Steps the assistant follows for a request with one of {@code words} (SPEC-INC-13, 13c; ADR-0035), as a
     * {@code SKILL.md}: front matter with its name and description, then the steps. Only from a trusted capability.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Skill(String name, List<String> words, String markdown) {

        public Skill {
            words = words == null ? List.of() : List.copyOf(words);
        }
    }

    /** Where the service answers; {@code health} is a path read when the capability activates. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Endpoint(String id, String name, String address, String description, String health) {
    }

    /**
     * An event the capability's service sends (SPEC-INC-09, 09a): its type, a JSON Schema for its {@code event}
     * member, the capability's endpoints whose data it may change, and the endpoint whose TMF hub delivers it.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Event(String type, String title, String description, JsonNode schema, List<String> affects, Hub hub) {

        public Event {
            affects = affects == null ? List.of() : List.copyOf(affects);
        }
    }

    /** Where a service's TMF hub is: one of the capability's endpoints and the hub's path on it ({@code /hub}). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hub(String endpoint, String path) {

        /** The hub's path, {@code /hub} unless the manifest says otherwise. */
        public String effectivePath() {
            return path == null || path.isBlank() ? "/hub" : path;
        }
    }

    /** An MCP server the capability reaches, by its streamable HTTP address (SPEC-INC-07, 07a). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record McpServer(String id, String name, String url, String description) {
    }

    /** A peer agent the capability reaches over A2A, by the address of its agent card (SPEC-INC-08, 08d). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Agent(String id, String name, String card, String description) {
    }

    /**
     * Tools of one MCP server offered to the assistant: named {@code <prefix>_<tool>}, only those in {@code include}
     * (all when it is absent) and not in {@code exclude} (SPEC-INC-07, 07b).
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ToolFilter(String server, String prefix, List<String> include, List<String> exclude) {

        public ToolFilter {
            include = include == null ? null : List.copyOf(include);
            exclude = exclude == null ? List.of() : List.copyOf(exclude);
        }

        /** The prefix of the names it gives tools: its own, or the capability's id with {@code -} as {@code _}. */
        public String effectivePrefix(String capabilityId) {
            return prefix != null ? prefix : capabilityId.replace('-', '_');
        }

        /** Whether the filter lets this tool through. */
        public boolean includes(String tool) {
            return (include == null || include.contains(tool)) && !exclude.contains(tool);
        }
    }

    /** A data view (SPEC-INC-05, decision 2) with its source nested, exactly as a gadget stores a source. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DataSource(String id, String title, String description, String gadgetType,
            Map<String, Object> values, Map<String, Object> source) {
    }

    /**
     * A gadget type drawn by a built in element ({@code @baseType}) with its own defaults (decision 10), or, since
     * SPEC-INC-07, by an MCP App ({@code app}): the service's own view of one of its tools.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Gadget(@JsonProperty("@type") String type, @JsonProperty("@baseType") String baseType, String title,
            String subtitle, String description, List<String> semanticTypes, String dataSource,
            Map<String, Object> values, String help, String icon, App app) {
    }

    /**
     * The MCP App that draws a gadget: the tool whose {@code ui://} resource is the view and whose result is its
     * data, the arguments it is called with, and the origins the view may reach beyond its own HTML.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record App(String server, String tool, Map<String, Object> arguments, List<String> origins) {

        public App {
            arguments = arguments == null ? Map.of() : Map.copyOf(arguments);
            origins = origins == null ? List.of() : List.copyOf(origins);
        }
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
