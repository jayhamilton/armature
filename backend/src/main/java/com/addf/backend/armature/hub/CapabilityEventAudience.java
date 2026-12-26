package com.addf.backend.armature.hub;

import java.util.Set;

import com.addf.backend.armature.capability.CapabilityEventReceived;
import com.addf.backend.armature.capability.CapabilityRegistry;
import com.addf.backend.armature.identity.Actor;
import org.springframework.stereotype.Component;

/**
 * A capability's service events reach anyone signed in while the capability is registered: capabilities are
 * Armature wide, and everyone signed in may read them (SPEC-INC-09, 09b).
 */
@Component
class CapabilityEventAudience implements HubAudience<CapabilityEventReceived> {

    private final CapabilityRegistry registry;

    CapabilityEventAudience(CapabilityRegistry registry) {
        this.registry = registry;
    }

    @Override
    public Class<CapabilityEventReceived> events() {
        return CapabilityEventReceived.class;
    }

    @Override
    public Set<String> types() {
        return Set.of(CapabilityEventReceived.TYPE);
    }

    @Override
    public String type(CapabilityEventReceived event) {
        return event.type();
    }

    @Override
    public String id(CapabilityEventReceived event) {
        return event.id().toString();
    }

    @Override
    public String source() {
        return "/armature/capability";
    }

    @Override
    public String subject(CapabilityEventReceived event) {
        return event.subject();
    }

    @Override
    public boolean reaches(CapabilityEventReceived event, Actor subscriber) {
        return registry.find(event.subject()).isPresent();
    }
}
