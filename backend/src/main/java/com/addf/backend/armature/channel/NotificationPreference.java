package com.addf.backend.armature.channel;

import java.util.List;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

/**
 * Where and how a person wants to be told (SPEC-INC-09, 09c): their channels in the order to try them. The in app
 * channel always follows the last, so nothing is lost when every outside channel fails.
 *
 * @param ownerId the person's id; one preference per person
 */
@AggregateRoot
public record NotificationPreference(@Identity String ownerId, String organizationId, List<Entry> channels) {

    public NotificationPreference {
        channels = List.copyOf(channels);
    }

    /** A person with no preference yet: the in app channel only. */
    public static NotificationPreference none(String ownerId, String organizationId) {
        return new NotificationPreference(ownerId, organizationId, List.of());
    }

    /** The address the person gave for a channel, if they gave one. */
    public java.util.Optional<String> address(String channel) {
        return channels.stream().filter(entry -> entry.channel().equals(channel)).map(Entry::address).findFirst();
    }

    /**
     * One channel in the chain.
     *
     * @param address where on that channel: an email address, a phone number, a webhook address
     * @param urgentOnly use it only for urgent notices (SMS, say); false when absent
     */
    public record Entry(String channel, String address, Boolean urgentOnly) {

        public Entry {
            urgentOnly = Boolean.TRUE.equals(urgentOnly);
        }
    }
}
