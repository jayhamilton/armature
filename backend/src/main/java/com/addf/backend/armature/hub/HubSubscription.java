package com.addf.backend.armature.hub;

import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

/**
 * A subscription to Armature's events at {@code /hub} (SPEC-INC-09, 09b): who made it, where to deliver, which event
 * types (all when empty), the secret deliveries are signed with, and how the last delivery went.
 *
 * @param eventTypes the types asked for, such as {@code dev.armature.board.published}; empty means every type
 * @param secret the Standard Webhooks secret, shown once when the subscription is made
 * @param lastDelivery the last delivery tried, or {@code null} before the first
 */
@AggregateRoot
public record HubSubscription(@Identity String id, String organizationId, String ownerId, String callback,
        Set<String> eventTypes, String secret, Instant creationDate, Delivery lastDelivery) {

    public HubSubscription {
        eventTypes = Set.copyOf(eventTypes);
    }

    /** Whether the subscriber asked for events of this type. */
    public boolean wants(String type) {
        return eventTypes.isEmpty() || eventTypes.contains(type);
    }

    /** The TMF 630 query the subscription was made with: {@code eventType=a,b}, or empty for every type. */
    public String query() {
        return eventTypes.isEmpty() ? "" : "eventType=" + String.join(",", new TreeSet<>(eventTypes));
    }

    /** The same subscription after a delivery. */
    public HubSubscription delivered(Delivery delivery) {
        return new HubSubscription(id, organizationId, ownerId, callback, eventTypes, secret, creationDate, delivery);
    }

    /**
     * How a delivery went.
     *
     * @param event the delivered event's id
     * @param type the delivered event's type
     * @param status the callback's last HTTP status, or 0 when it never answered
     * @param attempts how many times it was sent
     */
    public record Delivery(String event, String type, Instant at, int status, int attempts) {

        /** Whether the callback took it (any 2xx). */
        public boolean succeeded() {
            return status >= 200 && status <= 299;
        }
    }
}
