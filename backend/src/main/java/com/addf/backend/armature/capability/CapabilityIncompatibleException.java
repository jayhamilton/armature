package com.addf.backend.armature.capability;

import java.util.List;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;

/**
 * A manifest's {@code engines.armature} range misses this platform's contract version: the capability is
 * refused rather than half loaded ({@code capability-incompatible}).
 */
public class CapabilityIncompatibleException extends ProblemException {

    public CapabilityIncompatibleException(String capabilityId, String range, SemanticVersion platform) {
        super(ProblemType.CAPABILITY_INCOMPATIBLE, "The capability '" + capabilityId + "' works with Armature " + range
                + ", and this Armature's contract version is " + platform + ". Nothing was registered.",
                List.of(new FieldProblem("/engines/armature", "does not include " + platform + ".")));
    }
}
