package com.addf.backend.armature.capability;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;
import tools.jackson.databind.JsonNode;

/**
 * A registered capability (SPEC-INC-06, 06a): its manifest, where it stands in its lifecycle, why its last
 * activation failed, and its settings. Immutable; every change returns a capability with {@code version} one
 * higher. Capabilities belong to the platform, not to an organization: what one contributes is there for
 * everyone, and only those with {@code capability:manage} change it.
 *
 * @param manifest the manifest as read, for its contributions
 * @param document the manifest exactly as registered, to give back
 * @param failure why the last activation failed, while {@code FAILED}; {@code null} otherwise
 * @param configuration setting values an administrator changed; defaults come from the manifest
 */
@AggregateRoot
public record Capability(@Identity String id, CapabilityManifest manifest, JsonNode document, CapabilityState state,
        CapabilityFailure failure, Map<String, Object> configuration, long version, Instant registeredAt,
        Instant lastUpdate) {

    public Capability {
        configuration = configuration == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(configuration));
    }

    /** A capability just read from a manifest, {@code DISCOVERED}. */
    public static Capability discovered(CapabilityManifest manifest, JsonNode document, CapabilityState initial, Instant now) {
        return new Capability(manifest.id(), manifest, document, initial, null, Map.of(), 1, now, now);
    }

    /** The same capability in another state; leaving {@code FAILED} forgets the failure. */
    public Capability transitioned(CapabilityState next, Instant now) {
        return new Capability(id, manifest, document, next, null, configuration, version + 1, registeredAt, now);
    }

    /** Activation failed: {@code FAILED}, with why. */
    public Capability failed(CapabilityState next, CapabilityFailure why, Instant now) {
        return new Capability(id, manifest, document, next, why, configuration, version + 1, registeredAt, now);
    }

    /** A new version of the manifest, in the state the upgrade leaves it in. */
    public Capability upgraded(CapabilityManifest newer, JsonNode newerDocument, CapabilityState next, Instant now) {
        return new Capability(id, newer, newerDocument, next, null, configuration, version + 1, registeredAt, now);
    }

    /** New setting values. */
    public Capability configured(Map<String, Object> values, Instant now) {
        return new Capability(id, manifest, document, state, failure, values, version + 1, registeredAt, now);
    }

    /** Whether its contributions are offered now (decision 7). */
    public boolean contributes() {
        return state.contributes();
    }
}
