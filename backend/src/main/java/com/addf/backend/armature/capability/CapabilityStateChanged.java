package com.addf.backend.armature.capability;

/**
 * A capability was registered, changed state, was upgraded, or was unregistered (then {@code state} is
 * {@code null}). An in process event (SPEC-INC-06, decision 9): what a capability contributes is read from the
 * registry, and listeners use this to forget what they derived from the old state.
 *
 * @param previous the state before, or {@code null} for a new registration
 */
public record CapabilityStateChanged(String capabilityId, String previous, String state) {
}
