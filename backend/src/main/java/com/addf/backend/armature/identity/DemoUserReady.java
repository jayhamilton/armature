package com.addf.backend.armature.identity;

/**
 * A demo user exists and has their roles (SPEC-INC-01c, decision 3), so other modules can set up demo
 * content for them, such as the demo services' board (SPEC-INC-04, 04b). Published at every startup
 * while demo users are on.
 */
public record DemoUserReady(String userId, String email) {
}
