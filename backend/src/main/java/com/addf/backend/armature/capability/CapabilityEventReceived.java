package com.addf.backend.armature.capability;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jmolecules.event.annotation.DomainEvent;

/**
 * A capability's service told Armature that something happened, by a webhook Armature checked (SPEC-INC-09, 09a):
 * the signature was the hub's, the type is one the manifest declares, and the event fits its schema. It says what
 * the service reported, not what it sent: anything that needs the service's data reads it through the usual path,
 * as a person. Schema: {@code contracts/events/dev.armature.capability.event-received.v1.schema.json}.
 *
 * @param subject the capability's id
 * @param eventType the service's event type, as the manifest declares it, such as {@code connection.degraded}
 * @param eventId the service's own id for the event, which a repeated delivery carries again
 * @param eventTime when the service says it happened
 * @param affects the addresses of the capability's endpoints whose data may have changed
 */
@DomainEvent(namespace = "capability", name = "event-received")
public record CapabilityEventReceived(UUID id, Instant time, String subject, String eventType, String eventId,
        Instant eventTime, List<String> affects) {

    public static final String TYPE = "dev.armature.capability.event-received";

    public CapabilityEventReceived {
        affects = List.copyOf(affects);
    }

    /** The stable type name of this event (not the service's event type). */
    public String type() {
        return TYPE;
    }

    /** The version of the event's schema. */
    public int schemaVersion() {
        return 1;
    }
}
