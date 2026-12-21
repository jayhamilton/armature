package com.addf.backend.armature.stream;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Replay by {@code Last-Event-ID} (SPEC-INC-04, decision 8). */
class EventLogTest {

    private final EventLog log = new EventLog(3);

    @Test
    void aClientThatReconnectsGetsWhatItMissedOnItsBoardOnly() {
        StreamEvent first = log.append("b1", "gadget.data.changed", Map.of());
        log.append("b2", "gadget.data.changed", Map.of());
        StreamEvent third = log.append("b1", "board.lifecycle", Map.of());

        assertThat(log.subscribe("b1", first.id(), event -> { })).hasValueSatisfying(missed ->
                assertThat(missed).containsExactly(third));
        assertThat(log.subscribe("b1", null, event -> { })).hasValueSatisfying(missed -> assertThat(missed).isEmpty());
    }

    @Test
    void aClientTooFarBehindIsToldToStartOver() {
        StreamEvent first = log.append("b1", "x", Map.of());
        for (int i = 0; i < 4; i++) {
            log.append("b1", "x", Map.of());
        }

        assertThat(log.subscribe("b1", first.id(), event -> { })).as("event 2 is no longer kept").isEmpty();
        assertThat(log.subscribe("b1", first.id() + 1, event -> { })).hasValueSatisfying(missed -> assertThat(missed).hasSize(3));
        assertThat(log.subscribe("b1", 99L, event -> { })).as("an id the server never gave").isEmpty();
    }

    @Test
    void subscribersSeeEveryNewEventInOrderUntilTheyLeave() {
        List<Long> seen = new ArrayList<>();
        java.util.function.Consumer<StreamEvent> subscriber = event -> seen.add(event.id());
        log.subscribe("b1", null, subscriber);
        long one = log.append("b1", "x", Map.of()).id();
        long two = log.append("b2", "x", Map.of()).id();
        log.unsubscribe(subscriber);
        log.append("b1", "x", Map.of());
        assertThat(seen).containsExactly(one, two);
    }
}
