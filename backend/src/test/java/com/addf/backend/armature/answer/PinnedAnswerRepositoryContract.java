package com.addf.backend.armature.answer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * What every {@link PinnedAnswerRepository} adapter must do. Each adapter's test extends this class and
 * supplies a fresh, empty repository.
 */
public abstract class PinnedAnswerRepositoryContract {

    private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private PinnedAnswerRepository repository;

    protected abstract PinnedAnswerRepository newRepository();

    @BeforeEach
    void freshRepository() {
        repository = newRepository();
    }

    @Test
    void aPinnedAnswerLoadsWithItsValueAndFailure() {
        PinnedAnswer pinned = repository.save(pinned("one", "answer-1", "alice", NOW));
        PinnedAnswer refreshing = repository.save(pinned.transitioned(new PinnedAnswerState.Refreshing(), NOW.plusSeconds(1)));
        PinnedAnswer failed = repository.save(refreshing.failed(new PinnedAnswerState.Failed(),
                new RefreshFailure("data-source-unavailable", "The data source did not answer", "Timed out."),
                NOW.plusSeconds(2)));

        assertThat(repository.findById("one")).contains(failed);
        assertThat(repository.findByAnswer("answer-1")).contains(failed);
        PinnedAnswer again = repository.save(failed.transitioned(new PinnedAnswerState.Refreshing(), NOW.plusSeconds(3)));
        PinnedAnswer fresh = repository.save(again.refreshed(new PinnedAnswerState.Fresh(),
                JSON.readTree("{\"value\":\"Slow\"}"), NOW.plusSeconds(4)));
        PinnedAnswer loaded = repository.findById("one").orElseThrow();
        assertThat(loaded).isEqualTo(fresh);
        assertThat(loaded.failure()).isNull();
        assertThat(loaded.value().get("value").asString()).isEqualTo("Slow");
        assertThat(loaded.version()).isEqualTo(5);
    }

    @Test
    void aSaveFromAnOlderVersionIsRefusedAndAnAnswerIsPinnedOnce() {
        PinnedAnswer pinned = repository.save(pinned("one", "answer-1", "alice", NOW));
        repository.save(pinned.transitioned(new PinnedAnswerState.Stale(), NOW));
        assertThatThrownBy(() -> repository.save(pinned.transitioned(new PinnedAnswerState.Refreshing(), NOW)))
                .isInstanceOf(PinnedAnswerChangedException.class);
        assertThatThrownBy(() -> repository.save(pinned("two", "answer-1", "alice", NOW)))
                .isInstanceOf(PinnedAnswerChangedException.class);
    }

    @Test
    void anOwnerSeesOnlyTheirOwnNewestFirstAndAllAreListedForTheRefresher() {
        repository.save(pinned("old", "a-old", "alice", NOW));
        repository.save(pinned("new", "a-new", "alice", NOW.plusSeconds(60)));
        repository.save(pinned("bobs", "a-bob", "bob", NOW.plusSeconds(30)));
        assertThat(repository.findByOwner("org", "alice")).extracting(PinnedAnswer::id).containsExactly("new", "old");
        assertThat(repository.findAll()).extracting(PinnedAnswer::id).containsExactly("old", "bobs", "new");

        repository.delete("old");
        assertThat(repository.findById("old")).isEmpty();
        assertThat(repository.findByAnswer("a-old")).isEmpty();
    }

    private static PinnedAnswer pinned(String id, String answerId, String owner, Instant at) {
        return new PinnedAnswer(id, "org", owner, answerId, "How is my site doing?", "board-1", "gadget-1",
                new PinnedAnswerState.Fresh(), JSON.readTree("{\"value\":\"Good\"}"), at, null, 1, at, at);
    }
}
