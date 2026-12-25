package com.addf.backend.armature.capability;

import com.addf.backend.armature.datasource.DataSourceGuard;
import com.addf.backend.armature.datasource.DataSourceSpec;
import org.springframework.stereotype.Component;

/**
 * Asked before any data source is read (SPEC-INC-06, 06b): a source that names a capability is read only while
 * that capability contributes. An inactive one is activated first, the implicit {@code onDataSource:} event;
 * one that is disabled, failed, or removed refuses the read with {@code capability-unavailable}, so a gadget
 * left on a board says why it is empty (decision 11). Sources that name no capability pass untouched.
 */
@Component
public class CapabilityGuard implements DataSourceGuard {

    private final CapabilityRegistry registry;

    public CapabilityGuard(CapabilityRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void check(DataSourceSpec spec) {
        String capabilityId = spec.text(CapabilityContributions.CAPABILITY_MEMBER).orElse(null);
        if (capabilityId == null) {
            return;
        }
        Capability capability = registry.find(capabilityId)
                .orElseThrow(() -> new CapabilityUnavailableException(capabilityId, "is not registered", false));
        if (!capability.contributes()) {
            throw new CapabilityUnavailableException(capabilityId, why(capability), true);
        }
        Capability activated = registry.activateIfInactive(capabilityId);
        if (!activated.contributes()) {
            throw new CapabilityUnavailableException(capabilityId, why(activated), true);
        }
    }

    private static String why(Capability capability) {
        return capability.state() instanceof CapabilityState.Disabled ? "an administrator disabled"
                : "could not be activated" + (capability.failure() == null ? "" : ": " + capability.failure().detail());
    }
}
