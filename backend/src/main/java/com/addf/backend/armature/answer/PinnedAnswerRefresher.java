package com.addf.backend.armature.answer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.datasource.DataSourceRegistry;
import com.addf.backend.armature.datasource.DataSourceSpec;
import com.addf.backend.armature.datasource.ExternalDataChanged;
import com.addf.backend.armature.datasource.GadgetData;
import com.addf.backend.armature.datasource.GadgetDataService;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Keeps pinned answers current (SPEC-INC-05, 05b, decision 8). A pinned answer is refreshed:
 *
 * <ul>
 * <li>when its data source pushes a change that covers it ({@link ExternalDataChanged}), at once;</li>
 * <li>when its value is older than {@code armature.answer.refresh-after} (default one hour), or it was
 * marked stale, at the next tick ({@code armature.answer.refresh-tick-ms}, default a minute);</li>
 * <li>when someone asks ({@code arm:refresh}).</li>
 * </ul>
 *
 * <p>Each refresh runs as the person who pinned the answer, through the pinned gadget's own data source
 * ({@link GadgetDataService#read}), so it reads exactly what the gadget shows and is refused exactly when
 * that person may no longer read the board. A refresh that runs longer than
 * {@code armature.answer.refresh-stuck-after} (default two minutes) is failed at the next tick, so a
 * crash in the middle of one never leaves a pinned answer {@code REFRESHING} for good.
 */
@Component
public class PinnedAnswerRefresher implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(PinnedAnswerRefresher.class);

    private final PinnedAnswerRepository pinned;
    private final PinnedAnswerService service;
    private final GadgetDataService data;
    private final DataSourceRegistry registry;
    private final BoardService boards;
    private final ActorResolver actors;
    private final Duration refreshAfter;
    private final Duration stuckAfter;
    private final Clock clock = Clock.systemUTC();
    private final Set<String> running = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform()
            .name("pinned-answer-refresh").daemon().factory());
    private final ExecutorService refreshes = Executors.newVirtualThreadPerTaskExecutor();

    public PinnedAnswerRefresher(PinnedAnswerRepository pinned, PinnedAnswerService service, GadgetDataService data,
            DataSourceRegistry registry, BoardService boards, ActorResolver actors,
            @Value("${armature.answer.refresh-after:PT1H}") Duration refreshAfter,
            @Value("${armature.answer.refresh-stuck-after:PT2M}") Duration stuckAfter,
            @Value("${armature.answer.refresh-tick-ms:60000}") long tickMillis) {
        this.pinned = pinned;
        this.service = service;
        this.data = data;
        this.registry = registry;
        this.boards = boards;
        this.actors = actors;
        this.refreshAfter = refreshAfter;
        this.stuckAfter = stuckAfter;
        ticker.scheduleWithFixedDelay(this::tick, tickMillis, tickMillis, TimeUnit.MILLISECONDS);
    }

    /**
     * Refreshes one pinned answer now and returns it as it ended: {@code FRESH}, {@code FAILED}, or as it
     * was when another refresh is already running. Empty when its gadget is gone and it was forgotten.
     */
    public Optional<PinnedAnswer> refresh(PinnedAnswer answer, RefreshCause cause) {
        Optional<PinnedAnswer> started;
        try {
            started = service.beginRefresh(answer.id());
        } catch (PinnedAnswerChangedException lost) {
            started = Optional.empty();
        }
        if (started.isEmpty()) {
            return pinned.findById(answer.id());
        }
        PinnedAnswer refreshing = started.get();
        Optional<Actor> owner = actors.resolve(refreshing.ownerId(), Map.of());
        if (owner.isEmpty()) {
            return Optional.of(service.fail(refreshing, new RefreshFailure(ProblemType.NOT_PERMITTED.slug(),
                    ProblemType.NOT_PERMITTED.title(), "The person who pinned this answer can no longer sign in.")));
        }
        try {
            GadgetData read = ActingAs.actor(owner.get(), () -> data.read(owner.get(), refreshing.gadgetId()));
            return Optional.of(service.succeed(refreshing, read.value(), cause));
        } catch (ResourceNotFoundException gone) {
            service.forget(refreshing);
            return Optional.empty();
        } catch (ProblemException problem) {
            return Optional.of(service.fail(refreshing, new RefreshFailure(problem.type().slug(), problem.type().title(),
                    problem.detail())));
        }
    }

    /** A source pushed a change: every pinned answer it covers is stale, and is refreshed at once. */
    @EventListener
    void externalDataChanged(ExternalDataChanged change) {
        refreshes.submit(() -> {
            for (PinnedAnswer answer : pinned.findAll()) {
                if (covers(answer, change.address())) {
                    service.markStale(answer.id());
                    refreshInBackground(answer, RefreshCause.PUSHED);
                }
            }
        });
    }

    /** Fails refreshes that never finished, and refreshes what is stale or old. */
    void tick() {
        try {
            Instant now = clock.instant();
            for (PinnedAnswer answer : pinned.findAll()) {
                String state = answer.state().name();
                if (state.equals("REFRESHING")) {
                    if (answer.lastUpdate().plus(stuckAfter).isBefore(now) && !running.contains(answer.id())) {
                        service.fail(answer, new RefreshFailure(ProblemType.DATA_SOURCE_UNAVAILABLE.slug(),
                                ProblemType.DATA_SOURCE_UNAVAILABLE.title(), "The refresh did not finish within "
                                        + stuckAfter.toSeconds() + " seconds."));
                    }
                } else if (due(answer, now)) {
                    refreshInBackground(answer, RefreshCause.DUE);
                }
            }
        } catch (RuntimeException e) {
            log.warn("Refreshing pinned answers failed", e);
        }
    }

    /** Stale, or older than {@code refresh-after}: by its last read, or for a failed one, its last try. */
    private boolean due(PinnedAnswer answer, Instant now) {
        if (answer.state().name().equals("STALE")) {
            return true;
        }
        Instant last = answer.state().name().equals("FAILED") ? answer.lastUpdate() : answer.refreshedAt();
        return !last.plus(refreshAfter).isAfter(now);
    }

    private void refreshInBackground(PinnedAnswer answer, RefreshCause cause) {
        if (!running.add(answer.id())) {
            return;
        }
        refreshes.submit(() -> {
            try {
                refresh(answer, cause);
            } catch (RuntimeException e) {
                log.warn("Refreshing pinned answer {} failed", answer.id(), e);
            } finally {
                running.remove(answer.id());
            }
        });
    }

    /** Whether the pinned gadget's data source reads under {@code address}, asked as its owner. */
    private boolean covers(PinnedAnswer answer, String address) {
        try {
            Optional<Actor> owner = actors.resolve(answer.ownerId(), Map.of());
            if (owner.isEmpty()) {
                return false;
            }
            GadgetInstance gadget = ActingAs.actor(owner.get(),
                    () -> boards.gadgetInstance(owner.get(), answer.gadgetId()).gadget());
            Optional<DataSourceSpec> source = data.dataSource(gadget);
            return source.isPresent() && registry.strategyFor(source.get()).covers(source.get(), address);
        } catch (ProblemException e) {
            return false;
        }
    }

    @Override
    public void destroy() {
        ticker.shutdownNow();
        refreshes.shutdownNow();
    }
}
