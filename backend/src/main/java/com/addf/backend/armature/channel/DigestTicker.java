package com.addf.backend.armature.channel;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Sends the digests that are due, every {@code armature.digest.tick-ms} (a minute) (SPEC-INC-09, 09d). */
@Component
class DigestTicker implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(DigestTicker.class);

    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform()
            .name("digest-ticker").daemon().factory());

    DigestTicker(DigestService digests, @Value("${armature.digest.tick-ms:60000}") long tickMillis) {
        ticker.scheduleWithFixedDelay(() -> {
            try {
                digests.sendDue();
            } catch (RuntimeException e) {
                log.warn("Sending digests failed", e);
            }
        }, tickMillis, tickMillis, TimeUnit.MILLISECONDS);
    }

    @Override
    public void destroy() {
        ticker.shutdownNow();
    }
}
