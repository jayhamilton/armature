package com.addf.backend.armature.model;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * What the model chain counts (SPEC-INC-10, 10d): each provider's requests by outcome, how long they took, and each
 * fall back from one provider to the next; and over the last {@value #WINDOW} turns, how many fell back at all.
 */
public class ModelMetrics {

    /** How many recent turns the fallback rate is taken over. */
    static final int WINDOW = 100;

    private final MeterRegistry meters;
    private final Deque<Boolean> recent = new ArrayDeque<>();

    public ModelMetrics(MeterRegistry meters) {
        this.meters = meters;
    }

    void request(String provider, String outcome, Duration took) {
        Counter.builder("armature.model.requests").description("Requests to a model provider, by how they ended")
                .tag("provider", provider).tag("outcome", outcome).register(meters).increment();
        Timer.builder("armature.model.duration").description("How long a model provider took to answer")
                .tag("provider", provider).register(meters).record(took);
    }

    void fellBack(String from, String to) {
        Counter.builder("armature.model.fallbacks").description("Turns passed from one model provider to the next")
                .tag("from", from).tag("to", to).register(meters).increment();
    }

    /** One turn ended; {@code fellBack} when any provider before the one that answered failed. */
    synchronized void turn(boolean fellBack) {
        recent.addLast(fellBack);
        while (recent.size() > WINDOW) {
            recent.removeFirst();
        }
    }

    /** The share of the recent turns that fell back, from 0 to 1; 0 before any turn. */
    public synchronized double fallbackRate() {
        if (recent.isEmpty()) {
            return 0;
        }
        return recent.stream().filter(Boolean::booleanValue).count() / (double) recent.size();
    }

    public synchronized int turns() {
        return recent.size();
    }
}
