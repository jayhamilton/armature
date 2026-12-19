package com.addf.backend.armature.problem;

/**
 * The request did not say who is calling, or said it with a session or token that is no longer
 * valid: the {@code authentication-required} problem (status 401). A browser signs in through the
 * backend for frontend; any other client presents a bearer token from Armature's issuer.
 */
public class AuthenticationRequiredException extends ProblemException {

    public AuthenticationRequiredException(String detail) {
        super(ProblemType.AUTHENTICATION_REQUIRED, detail);
    }
}
