package com.addf.backend.armature.problem;

/**
 * A change was sent without saying which version of the resource it was made against: the
 * {@code precondition-required} problem (RFC 6585, status 428). The client reads the resource,
 * keeps its {@code ETag}, and sends it back in {@code If-Match}.
 */
public class PreconditionRequiredException extends ProblemException {

    public PreconditionRequiredException(String resourceType) {
        super(ProblemType.PRECONDITION_REQUIRED, "Changing a " + resourceType + " needs an If-Match header with the "
                + "ETag you last read, so a change made from an old copy cannot overwrite a newer one. Read the "
                + resourceType + ", then send its ETag in If-Match.");
    }
}
