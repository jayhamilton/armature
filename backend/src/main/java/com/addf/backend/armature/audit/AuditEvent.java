package com.addf.backend.armature.audit;

import java.time.Instant;
import java.util.Objects;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * One entry in the audit trail: what was asked, by whom, for which organization, and how it ended.
 *
 * @param organizationId the organization the person acted in; null when nobody known was signed in
 * @param actorId the person's user id, or null for someone not signed in
 * @param actorName the person's display name, or the sign in name tried
 * @param peer the client id of the agent acting for the person, or null
 * @param action a dotted name: the resource and what was asked of it ({@code board.lock}, {@code identity.signed-in})
 * @param resourceType the resource's {@code @type} path name ({@code board}), or null
 * @param resourceId the resource's id, or null
 * @param detail one line on what happened; never a secret, a token, a password, or a request body
 */
@ValueObject
public record AuditEvent(String id, Instant occurredAt, String organizationId, String actorId, String actorName,
        String peer, String action, Outcome outcome, String resourceType, String resourceId, String detail) {

    public AuditEvent {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(outcome, "outcome");
    }

    /** How a request ended. */
    public enum Outcome {
        /** Done as asked. */
        SUCCEEDED,
        /** Refused: not signed in, not permitted, or a sign in that failed. */
        REFUSED,
        /** Allowed, but did not happen: invalid, a conflict, an error. */
        FAILED;

        public String code() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public static Outcome fromCode(String code) {
            return valueOf(code.toUpperCase(java.util.Locale.ROOT));
        }
    }
}
