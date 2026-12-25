package com.addf.backend.armature.capability;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Why a capability's last activation failed: the problem it met, as {@code type} (a problem slug),
 * {@code title}, and {@code detail}, so an administrator sees the same words a client would have.
 */
@ValueObject
public record CapabilityFailure(String type, String title, String detail) {
}
