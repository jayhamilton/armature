package com.addf.backend.armature.channel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What every {@link NotificationPreferenceRepository} adapter must do. Each adapter's test extends this class and
 * supplies a fresh, empty repository.
 */
public abstract class NotificationPreferenceRepositoryContract {

    private NotificationPreferenceRepository repository;

    protected abstract NotificationPreferenceRepository newRepository();

    @BeforeEach
    void freshRepository() {
        repository = newRepository();
    }

    @Test
    void aPreferenceKeepsItsChannelsInOrderAndASaveReplacesIt() {
        assertThat(repository.findByOwner("alice")).isEmpty();
        repository.save(new NotificationPreference("alice", "org-1", List.of(
                new NotificationPreference.Entry("teams", "https://teams.example.invalid/webhook/a", false),
                new NotificationPreference.Entry("sms", "+12015550123", true))));
        assertThat(repository.findByOwner("alice").orElseThrow().channels()).containsExactly(
                new NotificationPreference.Entry("teams", "https://teams.example.invalid/webhook/a", false),
                new NotificationPreference.Entry("sms", "+12015550123", true));

        repository.save(new NotificationPreference("alice", "org-1", List.of(
                new NotificationPreference.Entry("email", "alice@example.com", false))));
        assertThat(repository.findByOwner("alice").orElseThrow().channels()).extracting(NotificationPreference.Entry::channel)
                .containsExactly("email");
        assertThat(repository.findByOwner("bob")).isEmpty();
    }
}
