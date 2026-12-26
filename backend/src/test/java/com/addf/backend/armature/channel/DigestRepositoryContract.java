package com.addf.backend.armature.channel;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** What every {@link DigestRepository} adapter must do; each adapter's test supplies a fresh, empty repository. */
public abstract class DigestRepositoryContract {

    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");
    private static final Digest.Schedule MONDAY = new Digest.Schedule("week", DayOfWeek.MONDAY, LocalTime.of(8, 0),
            ZoneId.of("America/New_York"));

    private DigestRepository repository;

    protected abstract DigestRepository newRepository();

    @BeforeEach
    void freshRepository() {
        repository = newRepository();
    }

    @Test
    void aDigestLoadsWithItsScheduleChannelsAndLastRun() {
        Digest made = repository.save(digest("one", "alice", NOW, MONDAY.next(NOW)));
        repository.save(made.ran(new Digest.Run(NOW.plusSeconds(60), "sent on teams, email", "n-1")));

        Digest loaded = repository.findById("one").orElseThrow();
        assertThat(loaded.schedule()).isEqualTo(MONDAY);
        assertThat(loaded.channels()).containsExactly("teams", "email");
        assertThat(loaded.lastRun()).isEqualTo(new Digest.Run(NOW.plusSeconds(60), "sent on teams, email", "n-1"));
        assertThat(loaded.nextRun()).isEqualTo(MONDAY.next(NOW.plusSeconds(60)));
    }

    @Test
    void dueDigestsAndOwnersDigests() {
        repository.save(digest("late", "alice", NOW, NOW.minusSeconds(60)));
        repository.save(digest("later", "alice", NOW.plusSeconds(1), NOW.plusSeconds(3600)));
        repository.save(digest("bobs", "bob", NOW, NOW));

        assertThat(repository.findDue(NOW)).extracting(Digest::id).containsExactlyInAnyOrder("late", "bobs");
        assertThat(repository.findByOwner("org-1", "alice")).extracting(Digest::id).containsExactly("late", "later");
        repository.delete("late");
        assertThat(repository.findById("late")).isEmpty();
    }

    private static Digest digest(String id, String owner, Instant created, Instant next) {
        return new Digest(id, owner, "org-1", "board-1", MONDAY, List.of("teams", "email"), created, next, null);
    }
}
