package com.addf.backend.armature.channel;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import com.addf.backend.armature.identity.Actor;
import org.springframework.stereotype.Service;

/**
 * Tells a person something (SPEC-INC-09, 09c): their preference decides the chain, the router delivers, and the
 * notification is kept with every channel tried.
 */
@Service
public class Notifier {

    private final NotificationPreferences preferences;
    private final ChannelRouter router;
    private final NotificationLog log;
    private final Clock clock = Clock.systemUTC();

    public Notifier(NotificationPreferences preferences, ChannelRouter router, NotificationLog log) {
        this.preferences = preferences;
        this.router = router;
        this.log = log;
    }

    /** Delivers on the first channel of the person's chain that takes it. */
    public Notification notify(Actor person, Notice notice) {
        NotificationPreference preference = preferences.of(person);
        return keep(person, notice, router.route(notice, preference));
    }

    /** Delivers on each named channel, to the person's address for it, without falling through (a digest). */
    public Notification notifyOn(Actor person, Notice notice, List<String> channels) {
        NotificationPreference preference = preferences.of(person);
        List<Notification.Attempt> attempts = channels.stream()
                .map(channel -> router.deliver(notice, channel, preference.address(channel).orElse(null))).toList();
        return keep(person, notice, attempts);
    }

    private Notification keep(Actor person, Notice notice, List<Notification.Attempt> attempts) {
        Notification notification = new Notification(UUID.randomUUID().toString(), person.userId(),
                person.organizationId(), clock.instant(), notice, attempts);
        log.add(notification);
        return notification;
    }
}
