package com.addf.backend.armature.stream;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * At most one notice per key per window, latest wins (ADR-0009, "Coalescing protects attention"): the
 * first change is sent at once; changes within the window after it collapse into one sent when the
 * window ends. A noisy source cannot make a calm board flicker.
 */
class Coalescer {

    private final Duration window;
    private final Clock clock;
    private final ScheduledExecutorService scheduler;
    private final Consumer<String> send;
    private final Map<String, Instant> lastSent = new HashMap<>();
    private final Set<String> pending = new HashSet<>();

    Coalescer(Duration window, Clock clock, ScheduledExecutorService scheduler, Consumer<String> send) {
        this.window = window;
        this.clock = clock;
        this.scheduler = scheduler;
        this.send = send;
    }

    synchronized void offer(String key) {
        if (pending.contains(key)) {
            return;
        }
        Instant now = clock.instant();
        Instant last = lastSent.get(key);
        if (last == null || !now.isBefore(last.plus(window))) {
            lastSent.put(key, now);
            send.accept(key);
            return;
        }
        pending.add(key);
        long delay = Duration.between(now, last.plus(window)).toMillis();
        scheduler.schedule(() -> flush(key), delay, TimeUnit.MILLISECONDS);
    }

    private synchronized void flush(String key) {
        pending.remove(key);
        lastSent.put(key, clock.instant());
        send.accept(key);
    }
}
