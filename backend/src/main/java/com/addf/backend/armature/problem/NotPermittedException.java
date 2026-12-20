package com.addf.backend.armature.problem;

/**
 * The caller is signed in and may see the resource, but may not do this to it: the
 * {@code not-permitted} problem (status 403). The detail names what was missing, such as a
 * permission, never the roles the caller lacks.
 */
public class NotPermittedException extends ProblemException {

    public NotPermittedException(String detail) {
        super(ProblemType.NOT_PERMITTED, detail);
    }

    /** Refused for want of one permission, for example {@code board:edit}. */
    public static NotPermittedException missing(String permission, String resourceType, String id) {
        return new NotPermittedException("This needs the '" + permission + "' permission on " + resourceType + " '" + id
                + "', which you do not have. Ask the board's owner or an admin of your organization for it.");
    }
}
