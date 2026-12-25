package com.addf.backend.armature.capability;

/**
 * A capability was saved from a version that is no longer the stored one: something else changed it first,
 * such as two activations starting at once. The one that lost does not happen.
 */
public class CapabilityChangedException extends RuntimeException {

    public CapabilityChangedException(String id) {
        super("Capability " + id + " changed since it was read.");
    }
}
