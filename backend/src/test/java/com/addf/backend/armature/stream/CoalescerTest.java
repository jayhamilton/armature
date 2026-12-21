package com.addf.backend.armature.stream;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** At most one notice per gadget per window, latest wins (ADR-0009). */
class CoalescerTest {

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final List<String> sent = new CopyOnWriteArrayList<>();
    private final Coalescer coalescer = new Coalescer(Duration.ofMillis(200), Clock.systemUTC(), scheduler, sent::add);

    @AfterEach
    void stop() {
        scheduler.shutdownNow();
    }

    @Test
    void aBurstBecomesOneNoticeNowAndOneWhenTheWindowEnds() throws InterruptedException {
        coalescer.offer("g1");
        coalescer.offer("g1");
        coalescer.offer("g1");
        coalescer.offer("g2");
        assertThat(sent).containsExactly("g1", "g2");

        Thread.sleep(500);
        assertThat(sent).containsExactly("g1", "g2", "g1");
    }

    @Test
    void aChangeAfterTheWindowIsSentAtOnce() throws InterruptedException {
        coalescer.offer("g1");
        Thread.sleep(300);
        coalescer.offer("g1");
        assertThat(sent).containsExactly("g1", "g1");
    }
}
