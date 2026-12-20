package com.addf.backend.armature.identity.internal;

/**
 * A person who can sign in. The id becomes the {@code sub} of every token and session, so it
 * never changes; the email is what the person types to sign in.
 *
 * @param passwordHash a {@code DelegatingPasswordEncoder} value such as {@code {bcrypt}$2a$...}
 */
public record UserAccount(String id, String organizationId, String email, String displayName, String passwordHash,
        boolean enabled) {
}
