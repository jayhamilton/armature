package com.addf.backend.armature.datasource;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ProblemException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Notices when the data of a gadget on a watched board changes (ADR-0009, SPEC-INC-04, 04c), and says so
 * with {@link GadgetDataChanged}. A board is watched while at least one event stream is open on it.
 *
 * <ul>
 * <li>{@code push}: an {@link ExternalDataChanged} that the gadget's source {@link DataSourceStrategy#covers
 * covers}.</li>
 * <li>{@code poll}: every {@code pollSeconds}, the server reads the source and compares the value with the
 * last one it read, so browsers never poll. A source that stops or starts answering counts as a change.</li>
 * <li>{@code none}: nothing.</li>
 * </ul>
 *
 * <p>Each board is read as the person who watches it, so a gadget is only ever read for someone who may
 * see it.
 */
@Component
public class GadgetWatch implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(GadgetWatch.class);

    /** A board somebody watches, and as whom it is read. */
    private record Watcher(String boardId, Actor actor) {
    }

    private final BoardService boards;
    private final GadgetDataService data;
    private final DataSourceRegistry registry;
    private final ApplicationEventPublisher events;
    private final Clock clock = Clock.systemUTC();
    private final Map<String, Watcher> watchers = new ConcurrentHashMap<>();
    private final Map<String, Instant> lastPolled = new ConcurrentHashMap<>();
    private final Map<String, JsonNode> lastValue = new ConcurrentHashMap<>();
    private final Set<String> polling = ConcurrentHashMap.newKeySet();
    /** Gadgets whose last poll failed, so a failure and a recovery are each said once. */
    private final Set<String> failing = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform()
            .name("gadget-watch").daemon().factory());
    private final ExecutorService fetches = Executors.newVirtualThreadPerTaskExecutor();

    public GadgetWatch(BoardService boards, GadgetDataService data, DataSourceRegistry registry,
            ApplicationEventPublisher events, @Value("${armature.datasource.poll-tick-ms:1000}") long tickMillis) {
        this.boards = boards;
        this.data = data;
        this.registry = registry;
        this.events = events;
        ticker.scheduleWithFixedDelay(this::poll, tickMillis, tickMillis, TimeUnit.MILLISECONDS);
    }

    /**
     * Starts watching a board for someone who may read it, until {@link #unwatch}.
     *
     * @return the watch's id
     */
    public String watch(Actor actor, String boardId) {
        String id = UUID.randomUUID().toString();
        watchers.put(id, new Watcher(boardId, actor));
        return id;
    }

    public void unwatch(String watchId) {
        watchers.remove(watchId);
    }

    /** A source pushed a change: every watched gadget whose source covers it changed. */
    @EventListener
    void externalDataChanged(ExternalDataChanged change) {
        for (String boardId : watchedBoards()) {
            for (GadgetInstance gadget : board(boardId).map(Board::gadgets).orElse(List.of())) {
                data.dataSource(gadget).filter(spec -> mode(spec) == UpdateMode.PUSH)
                        .filter(spec -> covers(spec, change.address()))
                        .ifPresent(spec -> events.publishEvent(new GadgetDataChanged(boardId, gadget.id())));
            }
        }
    }

    /** Reads every polled gadget whose interval has passed, and reports those whose value changed. */
    private void poll() {
        Instant now = clock.instant();
        for (String boardId : watchedBoards()) {
            Optional<Board> board = board(boardId);
            if (board.isEmpty()) {
                continue;
            }
            String organizationId = board.get().ownership().organizationId();
            for (GadgetInstance gadget : board.get().gadgets()) {
                Optional<DataSourceSpec> source = data.dataSource(gadget).filter(spec -> mode(spec) == UpdateMode.POLL);
                if (source.isEmpty()) {
                    continue;
                }
                Instant last = lastPolled.get(gadget.id());
                if (last != null && now.isBefore(last.plusSeconds(pollSeconds(source.get(), organizationId)))
                        || !polling.add(gadget.id())) {
                    continue;
                }
                lastPolled.put(gadget.id(), now);
                fetches.submit(() -> pollOne(boardId, gadget.id(), source.get(), organizationId));
            }
        }
    }

    private void pollOne(String boardId, String gadgetId, DataSourceSpec spec, String organizationId) {
        try {
            JsonNode value = data.value(spec, organizationId);
            JsonNode previous = lastValue.put(gadgetId, value);
            boolean recovered = failing.remove(gadgetId);
            if (recovered || previous != null && !previous.equals(value)) {
                events.publishEvent(new GadgetDataChanged(boardId, gadgetId));
            }
        } catch (ProblemException e) {
            log.debug("Polling gadget {} failed: {}", gadgetId, e.getMessage());
            // The browser reads the gadget again and learns why, instead of showing old values as current ones.
            if (failing.add(gadgetId)) {
                events.publishEvent(new GadgetDataChanged(boardId, gadgetId));
            }
        } finally {
            polling.remove(gadgetId);
        }
    }

    private List<String> watchedBoards() {
        return watchers.values().stream().map(Watcher::boardId).distinct().toList();
    }

    /** The board, read as one of the people watching it; empty when nobody may read it any more. */
    private Optional<Board> board(String boardId) {
        Optional<Watcher> watcher = watchers.values().stream().filter(w -> w.boardId().equals(boardId)).findFirst();
        if (watcher.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(ActingAs.actor(watcher.get().actor(),
                    () -> boards.board(watcher.get().actor(), boardId)));
        } catch (ProblemException e) {
            return Optional.empty();
        }
    }

    /** The interval of the source that is read, which a dataset sets for all its gadgets. */
    private int pollSeconds(DataSourceSpec named, String organizationId) {
        try {
            return data.resolve(named, organizationId).pollSeconds();
        } catch (ProblemException e) {
            return named.pollSeconds();
        }
    }

    private UpdateMode mode(DataSourceSpec spec) {
        try {
            return spec.updateMode();
        } catch (ProblemException e) {
            return UpdateMode.NONE;
        }
    }

    private boolean covers(DataSourceSpec spec, String address) {
        try {
            return registry.strategyFor(spec).covers(spec, address);
        } catch (ProblemException e) {
            return false;
        }
    }

    @Override
    public void destroy() {
        ticker.shutdownNow();
        fetches.shutdownNow();
    }
}
