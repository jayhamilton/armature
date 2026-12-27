package com.addf.backend.armature.capability;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.addf.backend.armature.agent.AssistantSkill;
import com.addf.backend.armature.agent.AssistantSkillProvider;
import com.addf.backend.armature.agent.GadgetLibrary;
import com.addf.backend.armature.agent.GadgetTypeContribution;
import com.addf.backend.armature.agent.GadgetTypeProvider;
import com.addf.backend.armature.datasource.DataView;
import com.addf.backend.armature.datasource.DataViewProvider;
import com.addf.backend.armature.help.HelpPage;
import com.addf.backend.armature.help.HelpPageProvider;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.stereotype.Component;

/**
 * What live capabilities contribute, handed to the modules that use it through the ports those modules own
 * (SPEC-INC-06, 06b, decision 6): data sources become {@link DataView}s, gadget types become
 * {@link GadgetTypeContribution}s, help pages become {@link HelpPage}s in the section {@code capabilities}, and
 * skills become {@link AssistantSkill}s.
 * Only capabilities whose state contributes are read (decision 7), on every call, so a contribution appears
 * when a capability is registered or enabled and goes when it is disabled, fails, or is removed.
 *
 * <h2>Pattern</h2>
 * Adapter: it adapts the registry's manifests to four ports it does not own.
 *
 * <h2>Principle</h2>
 * Dependency inversion: the agent, datasource, and help modules define what they need; this module depends on
 * them, never the reverse, so they stay unaware that capabilities exist.
 *
 * <h2>Why here</h2>
 * One translation from manifest to platform, so a contribution point added to the manifest has one place to
 * become real.
 *
 * <h2>How to extend</h2>
 * A new contribution point is a new port in the module it extends and a method here that implements it.
 *
 * <h2>See also</h2>
 * {@code docs/extension/contribution-points.md}, {@code CapabilityContributionsApiTest}.
 */
@Component
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.DEPENDENCY_INVERSION, note = "Implements ports owned by the modules it extends.")
public class CapabilityContributions implements DataViewProvider, GadgetTypeProvider, HelpPageProvider,
        AssistantSkillProvider {

    /** The member a contributed data source carries, naming its capability for {@link CapabilityGuard}. */
    public static final String CAPABILITY_MEMBER = "capability";

    /** The member a contributed data source carries, naming its data view, for {@code when} clauses (06c). */
    public static final String VIEW_MEMBER = "view";

    /** The member an MCP App gadget's source carries, so a placed gadget is known to be drawn by its app (07c). */
    public static final String APP_MEMBER = "app";

    private final CapabilityRegistry registry;

    public CapabilityContributions(CapabilityRegistry registry) {
        this.registry = registry;
    }

    @Override
    public List<DataView> dataViews() {
        List<DataView> views = new ArrayList<>();
        for (Capability capability : live()) {
            for (CapabilityManifest.DataSource source : capability.manifest().contributes().dataSources()) {
                views.add(new DataView(source.id(), source.title(), source.description(), source.gadgetType(),
                        source.values(), marked(capability.id(), source.id(), source.source())));
            }
        }
        return views;
    }

    @Override
    public List<GadgetTypeContribution> gadgetTypes() {
        List<GadgetTypeContribution> types = new ArrayList<>();
        for (Capability capability : live()) {
            CapabilityManifest.Contributes contributes = capability.manifest().contributes();
            for (CapabilityManifest.Gadget gadget : contributes.gadgets()) {
                Map<String, Object> source = gadget.app() != null ? appSource(capability, gadget)
                        : dataSource(capability, gadget.dataSource()).orElse(null);
                String drawnBy = gadget.app() != null ? GadgetLibrary.MCP_APP : gadget.baseType();
                types.add(new GadgetTypeContribution(gadget.type(), drawnBy, gadget.title(), gadget.subtitle(),
                        gadget.description(), gadget.semanticTypes(), gadget.icon(), gadget.values(), source,
                        capability.id(), gadget.help() == null ? null : HelpPageProvider.SECTION + "/"
                                + helpSlug(capability.id(), gadget.help())));
            }
        }
        return types;
    }

    @Override
    public List<HelpPage> helpPages() {
        List<HelpPage> pages = new ArrayList<>();
        for (Capability capability : live()) {
            for (CapabilityManifest.Help page : capability.manifest().contributes().help()) {
                pages.add(HelpPage.parse(HelpPageProvider.SECTION, helpSlug(capability.id(), page.slug()), page.markdown()));
            }
        }
        return pages;
    }

    @Override
    public List<AssistantSkill> skills() {
        List<AssistantSkill> skills = new ArrayList<>();
        for (Capability capability : live()) {
            // The validator refuses skills below trusted; asked again here, where it matters.
            if (capability.manifest().trustLevel().atLeast(Trust.TRUSTED)) {
                capability.manifest().contributes().skills().forEach(skill -> skills.add(new AssistantSkill(skill.name(),
                        capability.manifest().displayName(), skill.words(), SkillDocument.of(skill.markdown()).body())));
            }
        }
        return skills;
    }

    /** A contributed page's slug in the help catalog: the capability's id, then the page's own slug. */
    public static String helpSlug(String capabilityId, String slug) {
        return capabilityId + "-" + slug;
    }

    private List<Capability> live() {
        return registry.capabilities().stream().filter(Capability::contributes).toList();
    }

    private Optional<Map<String, Object>> dataSource(Capability capability, String id) {
        if (id == null) {
            return Optional.empty();
        }
        return capability.manifest().contributes().dataSources().stream().filter(source -> source.id().equals(id))
                .findFirst().map(source -> marked(capability.id(), source.id(), source.source()));
    }

    /**
     * What an MCP App gadget reads (SPEC-INC-07, decision 7): its tool through {@code McpToolSource}, polled, marked
     * {@value #APP_MEMBER} so the app's view and its tool calls can be found from a placed gadget.
     */
    private static Map<String, Object> appSource(Capability capability, CapabilityManifest.Gadget gadget) {
        Map<String, Object> source = new LinkedHashMap<>();
        source.put("@type", McpToolSource.TYPE);
        source.put("server", gadget.app().server());
        source.put("tool", gadget.app().tool());
        source.put("arguments", gadget.app().arguments());
        source.put("updateMode", "poll");
        source.put("pollSeconds", 60);
        source.put(APP_MEMBER, true);
        return marked(capability.id(), gadget.type(), source);
    }

    /** The source as a gadget stores it, naming its capability and view, so a placed gadget knows whose it is. */
    private static Map<String, Object> marked(String capabilityId, String viewId, Map<String, Object> source) {
        Map<String, Object> marked = new LinkedHashMap<>(source);
        marked.put(CAPABILITY_MEMBER, capabilityId);
        marked.put(VIEW_MEMBER, viewId);
        return marked;
    }
}
