package com.addf.backend.armature.capability;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.board.BoardLinks;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.stereotype.Component;

/**
 * The HAL {@code _links} of a capability (SPEC-INC-06, 06a): {@code self}, and for those who may manage
 * capabilities, one link per lifecycle event the current state accepts ({@code arm:activate},
 * {@code arm:retry}, {@code arm:disable}, {@code arm:enable}) and {@code arm:unregister} when it may be removed.
 * Everyone else sees {@code self} only (ADR-0004: a link appears only when the lifecycle and the access policy
 * both allow it).
 *
 * <h2>Pattern</h2>
 * Builder, as {@code BoardLinks}.
 *
 * <h2>Principle</h2>
 * Single responsibility: the one place that decides a capability's links, asking the lifecycle the same
 * question {@link CapabilityRegistry} asks before it changes one.
 *
 * <h2>Why here</h2>
 * The capabilities page in each host (06e) shows its buttons from these links alone.
 *
 * <h2>How to extend</h2>
 * A new administrator facing event gets its relation in {@link #OFFERED}.
 *
 * <h2>See also</h2>
 * {@code docs/api/link-relations.md}, {@code CapabilityApiTest}.
 */
@Component
@DesignPattern(pattern = Pattern.BUILDER, role = "Builder", doc = "docs/patterns/builder.md")
@SolidPrinciple(value = Principle.SINGLE_RESPONSIBILITY, note = "The one place that decides a capability's links.")
public class CapabilityLinks {

    /** The events offered to administrators as links, with each link's title. */
    static final Map<CapabilityEvent, String> OFFERED = offered();

    private final CapabilityRegistry registry;

    public CapabilityLinks(CapabilityRegistry registry) {
        this.registry = registry;
    }

    public Map<String, Object> capability(Actor actor, Capability capability) {
        Map<String, Object> links = new LinkedHashMap<>();
        String href = CapabilityRepresentations.href(capability.id());
        links.put("self", Map.of("href", href));
        links.put("curies", List.of(BoardLinks.CURIE));
        if (!registry.mayManage(actor)) {
            return links;
        }
        OFFERED.forEach((event, title) -> {
            if (capability.state().allowedEvents().contains(event)) {
                links.put("arm:" + event.pathName(), link(href + "/" + event.pathName(), title));
            }
        });
        if (capability.manifest().contributes().configuration() != null) {
            links.put("arm:configuration", link(href + "/configuration", "Read and change this capability's settings"));
        }
        if (CapabilityRegistry.mayUnregister(capability)) {
            links.put("arm:unregister", link(href, "Remove this capability"));
        }
        return links;
    }

    private static Map<CapabilityEvent, String> offered() {
        Map<CapabilityEvent, String> offered = new LinkedHashMap<>();
        offered.put(CapabilityEvent.ACTIVATE, "Activate this capability now");
        offered.put(CapabilityEvent.RETRY, "Try activating this capability again");
        offered.put(CapabilityEvent.DISABLE, "Disable this capability and remove its contributions");
        offered.put(CapabilityEvent.ENABLE, "Enable this capability again");
        return offered;
    }

    private static Map<String, Object> link(String href, String title) {
        return Map.of("href", href, "title", title);
    }
}
