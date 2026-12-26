package com.addf.backend.armature.channel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import org.springframework.stereotype.Service;

/**
 * Reads and sets a person's notification preference (SPEC-INC-09, 09c). Each channel must be one Armature has, named
 * once, with an address that channel can use; the in app channel is not listed, since it ends every chain anyway.
 */
@Service
public class NotificationPreferences {

    private final NotificationPreferenceRepository repository;
    private final ChannelRouter router;

    public NotificationPreferences(NotificationPreferenceRepository repository, ChannelRouter router) {
        this.repository = repository;
        this.router = router;
    }

    /** The person's preference, or none (in app only) when they have not set one. */
    public NotificationPreference of(Actor person) {
        return repository.findByOwner(person.userId())
                .orElseGet(() -> NotificationPreference.none(person.userId(), person.organizationId()));
    }

    /**
     * Replaces the person's preference.
     *
     * @throws InvalidRequestException naming each entry that cannot be used
     */
    public NotificationPreference set(Actor person, List<NotificationPreference.Entry> channels) {
        List<FieldProblem> problems = new ArrayList<>();
        Set<String> named = new HashSet<>();
        for (int i = 0; i < channels.size(); i++) {
            NotificationPreference.Entry entry = channels.get(i);
            String at = "/channels/" + i;
            OutboundChannel channel = entry.channel() == null ? null : router.channels().get(entry.channel());
            if (channel == null || entry.channel().equals(Channels.InApp.ID)) {
                problems.add(new FieldProblem(at + "/channel", "must be one of email, sms, teams, or slack."));
                continue;
            }
            if (!named.add(entry.channel())) {
                problems.add(new FieldProblem(at + "/channel", "is named twice."));
            }
            channel.addressProblem(entry.address()).ifPresent(problem -> problems.add(new FieldProblem(at + "/address",
                    problem)));
        }
        if (!problems.isEmpty()) {
            throw new InvalidRequestException(problems);
        }
        return repository.save(new NotificationPreference(person.userId(), person.organizationId(), channels));
    }

    /** Sets a preference only when the person has none (the demo's users). */
    public void setIfAbsent(Actor person, List<NotificationPreference.Entry> channels) {
        if (repository.findByOwner(person.userId()).isEmpty()) {
            set(person, channels);
        }
    }
}
