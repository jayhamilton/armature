package com.addf.backend.armature.stream;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.datasource.GadgetWatch;
import com.addf.backend.armature.identity.Actor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.http.MediaType;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * {@code GET /eventStream?board={id}}: a board's events as Server Sent Events, one stream per client
 * (ADR-0009). Opening it needs read access to the board; while it is open, the board's gadgets are
 * watched for data changes ({@link GadgetWatch}).
 *
 * <p>When the application shuts down, every open stream is ended first, so the web server's graceful
 * shutdown does not wait for streams that would otherwise stay open for up to {@link #STREAM_LIFETIME}.
 * Browsers reconnect with {@code Last-Event-ID} on their own.
 */
@PrimaryAdapter
@RestController
@Tag(name = "Event stream", description = "A board's events, as Server Sent Events")
class EventStreamController implements DisposableBean {

    /** How long one stream stays open; the browser reconnects by itself, with {@code Last-Event-ID}. */
    static final Duration STREAM_LIFETIME = Duration.ofMinutes(30);

    /** A comment line this often keeps proxies from closing a quiet stream. */
    static final Duration KEEP_ALIVE = Duration.ofSeconds(15);

    private final BoardService boards;
    private final GadgetWatch watch;
    private final EventLog log;
    private final ScheduledExecutorService keepAlive = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform()
            .name("stream-keep-alive").daemon().factory());

    private final ApplicationEventPublisher events;

    /** The streams open now, ended together when the application shuts down. */
    private final Set<SseEmitter> open = ConcurrentHashMap.newKeySet();

    EventStreamController(BoardService boards, GadgetWatch watch, EventLog log, ApplicationEventPublisher events) {
        this.events = events;
        this.boards = boards;
        this.watch = watch;
        this.log = log;
    }

    @Operation(summary = "Follow a board's events", description = "Events: gadget.data.changed (follow its data "
            + "link) and board.lifecycle. Reconnect with Last-Event-ID (or lastEventId) to get what was missed; "
            + "reset means it was too long ago, so read the board again.")
    @GetMapping("/eventStream")
    SseEmitter stream(Actor actor, @RequestParam String board,
            @RequestHeader(name = "Last-Event-ID", required = false) String lastEventIdHeader,
            @RequestParam(name = "lastEventId", required = false) String lastEventIdParam) {
        boards.board(actor, board);
        events.publishEvent(new BoardStreamOpened(board));
        Long lastSeen = parse(lastEventIdHeader != null ? lastEventIdHeader : lastEventIdParam);
        SseEmitter emitter = new SseEmitter(STREAM_LIFETIME.toMillis());
        ExecutorService sender = Executors.newSingleThreadExecutor(Thread.ofVirtual().name("stream-" + board).factory());
        Consumer<StreamEvent> subscriber = event -> {
            if (event.boardId().equals(board)) {
                sender.submit(() -> send(emitter, event));
            }
        };
        String watchId = watch.watch(actor, board);
        Optional<List<StreamEvent>> replay = log.subscribe(board, lastSeen, subscriber);
        sender.submit(() -> {
            if (replay.isEmpty()) {
                send(emitter, new StreamEvent(log.lastId(), board, "reset", Map.of("_links",
                        Map.of("board", Map.of("href", "/board/" + board)))));
            } else {
                replay.get().forEach(event -> send(emitter, event));
            }
        });
        ScheduledFuture<?> beat = keepAlive.scheduleAtFixedRate(() -> sender.submit(() -> comment(emitter)),
                KEEP_ALIVE.toMillis(), KEEP_ALIVE.toMillis(), TimeUnit.MILLISECONDS);
        open.add(emitter);
        Runnable close = () -> {
            open.remove(emitter);
            beat.cancel(false);
            log.unsubscribe(subscriber);
            watch.unwatch(watchId);
            sender.shutdown();
        };
        emitter.onCompletion(close);
        emitter.onTimeout(close);
        emitter.onError(error -> close.run());
        return emitter;
    }

    private static void send(SseEmitter emitter, StreamEvent event) {
        try {
            emitter.send(SseEmitter.event().id(Long.toString(event.id())).name(event.name()).data(event.data(),
                    MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            emitter.completeWithError(e);
        }
    }

    private static void comment(SseEmitter emitter) {
        try {
            emitter.send(SseEmitter.event().comment("keep-alive"));
        } catch (IOException | IllegalStateException e) {
            emitter.completeWithError(e);
        }
    }

    private static Long parse(String lastEventId) {
        if (lastEventId == null || lastEventId.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(lastEventId.trim());
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    /**
     * Ends every open stream. Runs on {@link ContextClosedEvent}, which Spring publishes before the web
     * server's graceful shutdown starts waiting for active requests.
     */
    @EventListener(ContextClosedEvent.class)
    void endOpenStreams() {
        List.copyOf(open).forEach(SseEmitter::complete);
    }

    /** How many streams are open now. */
    int openStreams() {
        return open.size();
    }

    @Override
    public void destroy() {
        keepAlive.shutdownNow();
    }
}
