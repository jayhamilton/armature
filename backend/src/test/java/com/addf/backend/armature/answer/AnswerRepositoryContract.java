package com.addf.backend.armature.answer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * What every {@link AnswerRepository} adapter must do. Each adapter's test extends this class and
 * supplies a fresh, empty repository.
 */
public abstract class AnswerRepositoryContract {

    private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private AnswerRepository repository;

    protected abstract AnswerRepository newRepository();

    @BeforeEach
    void freshRepository() {
        repository = newRepository();
    }

    @Test
    void anAnswerLoadsWithItsGadgetAndData() {
        Answer saved = repository.save(answer("one", "alice", NOW));
        Answer loaded = repository.findById("one").orElseThrow();
        assertThat(loaded).isEqualTo(saved);
        assertThat(loaded.gadget().dataSource()).isEqualTo(Map.of("@type", "StaticJsonSource", "value", 42));
        assertThat(loaded.value().at("/0/value").asInt()).isEqualTo(3);
    }

    @Test
    void anAnswerIsKeptOnce() {
        repository.save(answer("one", "alice", NOW));
        assertThatThrownBy(() -> repository.save(answer("one", "alice", NOW))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anAuthorSeesOnlyTheirOwnNewestFirst() {
        repository.save(answer("old", "alice", NOW));
        repository.save(answer("new", "alice", NOW.plusSeconds(60)));
        repository.save(answer("bobs", "bob", NOW));
        assertThat(repository.findByAuthor("org", "alice")).extracting(Answer::id).containsExactly("new", "old");
        assertThat(repository.findByAuthor("other", "alice")).isEmpty();
        assertThat(repository.findById("missing")).isEmpty();
    }

    private static Answer answer(String id, String author, Instant at) {
        return new Answer(id, "org", author, "How many?", new AnswerGadget("BarChartComponent", "Counts",
                Map.of("gadget", Map.of("componentType", "BarChartComponent"),
                        "dataSource", Map.of("@type", "StaticJsonSource", "value", 42))),
                JSON.readTree("[{\"name\":\"a\",\"value\":3}]"), at);
    }
}
