package com.addf.backend.armature.capability;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;

import com.addf.backend.armature.agent.NavigableResources;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import com.addf.backend.armature.problem.ProblemException;
import org.springframework.stereotype.Component;

/**
 * The capabilities as the assistant reads them (SPEC-INC-20, 20a): {@code /capability} lists every capability with its
 * state and what it adds, and {@code /capability/{id}} says what one adds by name (data views, gadget types, skills,
 * tools) and why a tool is not offered. It reads what {@code GET /capability}, {@code GET /capability/{id}}, and
 * {@code GET /capability/{id}/tool} give the same person, in fewer words, and the links are the ones that person
 * is offered.
 *
 * <h2>Pattern</h2>
 * Adapter: the capability registry adapted to the agent module's {@link NavigableResources}.
 *
 * <h2>Principle</h2>
 * Dependency inversion: the agent asks every {@link NavigableResources} for an href it cannot read itself, and knows
 * nothing of capabilities.
 *
 * <h2>Why here</h2>
 * What a capability adds, and which of its tools are offered and why, is the capability module's knowledge
 * ({@link CapabilityTools}). Before this the assistant could follow board links only, so it could not say which
 * capabilities were installed, although the plan has agents follow capability links too (ADR-0029).
 *
 * <h2>How to extend</h2>
 * Another family of resources the assistant should read is another {@link NavigableResources}; the tool and its
 * description stay as they are.
 *
 * <h2>See also</h2>
 * ADR-0029, {@code docs/agent/tool-selection.md}, {@link CapabilityTools}.
 */
@Component
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.DEPENDENCY_INVERSION, note = "Implements the agent module's NavigableResources.")
public class CapabilityNavigation implements NavigableResources {

    private static final String LIST = "/capability";
    private static final java.util.regex.Pattern ONE = java.util.regex.Pattern.compile("^/capability/([^/?#]+)$");

    private final CapabilityRegistry registry;
    private final CapabilityLinks links;
    private final CapabilityTools tools;

    public CapabilityNavigation(CapabilityRegistry registry, CapabilityLinks links, CapabilityTools tools) {
        this.registry = registry;
        this.links = links;
        this.tools = tools;
    }

    @Override
    public String name() {
        return "capabilities";
    }

    @Override
    public String href() {
        return LIST;
    }

    @Override
    public String description() {
        return "The capabilities installed (connected services and extensions), each with its state and what it adds.";
    }

    @Override
    public Optional<Map<String, Object>> read(Actor actor, String href) {
        if (LIST.equals(href)) {
            return Optional.of(list(actor));
        }
        Matcher one = ONE.matcher(href);
        if (one.matches()) {
            return Optional.of(one(actor, registry.capability(one.group(1))));
        }
        return Optional.empty();
    }

    private Map<String, Object> list(Actor actor) {
        List<Map<String, Object>> capabilities = registry.capabilities().stream().map(capability -> {
            Map<String, Object> entry = summary(capability);
            entry.put("adds", adds(capability.manifest().contributes()));
            return entry;
        }).toList();
        Map<String, Object> list = new LinkedHashMap<>();
        list.put("capabilities", capabilities);
        list.put("states", "ACTIVE: in use, its contributions are offered. INACTIVE: registered and ready, activated on "
                + "first use. FAILED: activation did not work, and failure says why. DISABLED: switched off by an "
                + "administrator. DISCOVERED, VALIDATED, ACTIVATING: steps while it is registered or activated.");
        list.put("next", "Read one with navigate_boards and its href for its data views, gadgets, skills, and tools.");
        if (registry.mayManage(actor)) {
            list.put("canManage", true);
        }
        return list;
    }

    private Map<String, Object> one(Actor actor, Capability capability) {
        CapabilityManifest manifest = capability.manifest();
        CapabilityManifest.Contributes contributes = manifest.contributes();
        Map<String, Object> view = summary(capability);
        view.put("publisher", manifest.publisher());
        view.put("version", manifest.version());
        view.put("offeredNow", capability.contributes());
        putIfAny(view, "dataViews", contributes.dataSources().stream()
                .map(source -> named(source.id(), source.title())).toList());
        putIfAny(view, "gadgetTypes", contributes.gadgets().stream()
                .map(gadget -> named(gadget.type(), gadget.title())).toList());
        putIfAny(view, "endpoints", contributes.endpoints().stream()
                .map(endpoint -> named(endpoint.id(), endpoint.name())).toList());
        putIfAny(view, "agents", contributes.agents().stream().map(agent -> named(agent.id(), agent.name())).toList());
        putIfAny(view, "commands", contributes.commands().stream()
                .map(command -> named(command.command(), command.title())).toList());
        putIfAny(view, "helpPages", contributes.help().stream().map(CapabilityManifest.Help::title).toList());
        if (!contributes.skills().isEmpty()) {
            view.put("skills", contributes.skills().stream().map(CapabilityManifest.Skill::name).toList());
            view.put("skillsUsed", manifest.trustLevel().atLeast(Trust.TRUSTED) && capability.contributes()
                    ? "The assistant follows these when a request has one of their words."
                    : "Not used now: skills are taken only from a trusted capability whose contributions are offered.");
        }
        if (contributes.configuration() != null && !contributes.configuration().properties().isEmpty()) {
            view.put("settings", contributes.configuration().properties().size());
        }
        if (!contributes.mcpServers().isEmpty()) {
            putTools(view, capability);
        }
        Map<String, String> offered = hrefs(links.capability(actor, capability));
        if (!offered.isEmpty()) {
            view.put("links", offered);
        }
        return view;
    }

    /** The tools its MCP servers list now, each with whether the assistant is offered it and why not. */
    private void putTools(Map<String, Object> view, Capability capability) {
        try {
            List<Map<String, Object>> listed = new ArrayList<>();
            for (CapabilityTools.OfferedTool tool : tools.listed(capability)) {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("name", tool.name());
                entry.put("description", tool.tool().description() != null ? tool.tool().description() : tool.tool().title());
                entry.put("offered", tool.offered());
                if (tool.why() != null) {
                    entry.put("why", tool.why());
                }
                listed.add(entry);
            }
            view.put("tools", listed);
        } catch (ProblemException unreachable) {
            view.put("tools", "Its tools could not be listed now: " + unreachable.detail());
        }
    }

    private static Map<String, Object> summary(Capability capability) {
        CapabilityManifest manifest = capability.manifest();
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", capability.id());
        entry.put("href", CapabilityRepresentations.href(capability.id()));
        entry.put("name", manifest.displayName());
        if (manifest.description() != null) {
            entry.put("description", manifest.description());
        }
        entry.put("state", capability.state().name());
        entry.put("trust", manifest.trustLevel().value());
        if (capability.failure() != null) {
            entry.put("failure", capability.failure().detail() != null ? capability.failure().detail()
                    : capability.failure().title());
        }
        return entry;
    }

    /** Only the contribution points it has, so a list stays short. */
    private static Map<String, Integer> adds(CapabilityManifest.Contributes contributes) {
        Map<String, Integer> adds = new LinkedHashMap<>();
        CapabilityRepresentations.counts(contributes).forEach((point, count) -> {
            if (count > 0) {
                adds.put(point, count);
            }
        });
        return adds;
    }

    private static String named(String id, String name) {
        return name == null || name.isBlank() || name.equals(id) ? id : id + ": " + name;
    }

    private static void putIfAny(Map<String, Object> view, String key, List<String> values) {
        if (!values.isEmpty()) {
            view.put(key, values);
        }
    }

    /** A {@code _links} object as relation to href, without {@code self} and the CURIE. */
    private static Map<String, String> hrefs(Map<String, Object> links) {
        Map<String, String> hrefs = new LinkedHashMap<>();
        links.forEach((relation, link) -> {
            if (link instanceof Map<?, ?> map && !relation.equals("self")) {
                hrefs.put(relation, String.valueOf(map.get("href")));
            }
        });
        return hrefs;
    }
}
