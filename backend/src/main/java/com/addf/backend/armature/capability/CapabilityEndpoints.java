package com.addf.backend.armature.capability;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import com.addf.backend.armature.datasource.EndpointStore;
import com.addf.backend.armature.datasource.EndpointTag;
import com.addf.backend.armature.datasource.EndpointWriteRequest;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Keeps each registered capability's endpoints in the endpoint store (SPEC-INC-06, 06b), where
 * {@code RestSource} reads addresses and the endpoint picker lists them, tagged with the capability. An
 * endpoint stays while its capability is registered, disabled or not: a disabled capability's gadgets are
 * refused by {@link CapabilityGuard} before any endpoint is read. Unregistering, or an upgrade that drops an
 * endpoint, removes it.
 */
@Component
class CapabilityEndpoints {

    private final CapabilityRegistry registry;
    private final EndpointStore endpoints;
    /** The endpoint ids last written for each capability, so the ones it no longer has can be removed. */
    private final Map<String, Set<String>> written = new ConcurrentHashMap<>();

    CapabilityEndpoints(CapabilityRegistry registry, EndpointStore endpoints) {
        this.registry = registry;
        this.endpoints = endpoints;
    }

    /** At start, for capabilities kept in PostgreSQL: the endpoint store is in memory. */
    @EventListener(ContextRefreshedEvent.class)
    void everyCapability() {
        registry.capabilities().forEach(this::write);
    }

    @EventListener
    void changed(CapabilityStateChanged change) {
        registry.find(change.capabilityId()).ifPresentOrElse(this::write,
                () -> remove(change.capabilityId(), Set.of()));
    }

    private void write(Capability capability) {
        List<CapabilityManifest.Endpoint> declared = capability.manifest().contributes().endpoints();
        for (CapabilityManifest.Endpoint endpoint : declared) {
            endpoints.put(endpoint.id(), new EndpointWriteRequest(
                    endpoint.name() == null ? endpoint.id() : endpoint.name(), endpoint.address(), endpoint.description(),
                    List.of(new EndpointTag("capability", capability.id())), "none", null, null, null));
        }
        Set<String> ids = declared.stream().map(CapabilityManifest.Endpoint::id).collect(Collectors.toSet());
        remove(capability.id(), ids);
        written.put(capability.id(), ids);
    }

    private void remove(String capabilityId, Set<String> keep) {
        Set<String> before = written.getOrDefault(capabilityId, Set.of());
        before.stream().filter(id -> !keep.contains(id)).forEach(endpoints::delete);
        if (keep.isEmpty()) {
            written.remove(capabilityId);
        }
    }
}
