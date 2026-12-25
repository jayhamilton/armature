package com.addf.backend.armature.capability;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;

/**
 * Something belongs to a capability that contributes nothing now, because it is disabled, failed to activate,
 * or was removed ({@code capability-unavailable}). A placed gadget answers this rather than disappearing
 * (SPEC-INC-06, decision 11); the link {@code capability} points at the capability while it is registered.
 */
public class CapabilityUnavailableException extends ProblemException {

    public CapabilityUnavailableException(String capabilityId, String why, boolean registered) {
        super(ProblemType.CAPABILITY_UNAVAILABLE, "This comes from the capability '" + capabilityId + "', which " + why
                + ". Nothing was read.", List.of(),
                registered ? Map.of("capability", CapabilityRepresentations.href(capabilityId)) : Map.of());
    }
}
