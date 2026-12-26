package com.addf.backend.armature.channel;

import java.time.Instant;
import java.util.List;

import org.jmolecules.ddd.annotation.Identity;

/**
 * A notice sent to one person, with every channel tried for it (SPEC-INC-09, 09c): what {@code /notification}
 * shows, and, while outside channels deliver to the outbox, exactly what each would have sent.
 *
 * @param attempts in the order tried; the last {@code DELIVERED} one is where the person was reached
 */
public record Notification(@Identity String id, String ownerId, String organizationId, Instant creationDate,
        Notice notice, List<Attempt> attempts) {

    public Notification {
        attempts = List.copyOf(attempts);
    }

    /** The channels it reached. */
    public List<String> deliveredOn() {
        return attempts.stream().filter(attempt -> attempt.outcome() == Outcome.DELIVERED).map(Attempt::channel).toList();
    }

    /** What happened on one channel. */
    public enum Outcome {
        /** The channel took it. */
        DELIVERED,
        /** Not tried: the entry is for urgent notices only, or the channel has no renderer. */
        SKIPPED,
        /** Tried and refused: no usable address, switched off, or the provider failed. */
        FAILED
    }

    /**
     * One channel tried.
     *
     * @param reason why it was skipped or failed, or where it went
     * @param rendering what was, or would have been, sent; {@code null} when skipped
     */
    public record Attempt(String channel, String address, Outcome outcome, String reason, Rendering rendering) {
    }
}
