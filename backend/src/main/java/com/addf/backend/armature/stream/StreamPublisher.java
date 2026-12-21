package com.addf.backend.armature.stream;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import com.addf.backend.armature.board.BoardLifecycleEvent;
import com.addf.backend.armature.datasource.GadgetDataChanged;
import com.addf.backend.armature.datasource.GadgetDataController;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.context.event.EventListener;

/**
 * Turns application events into stream events: thin, with the links to read what changed (ADR-0009).
 * Data changes are coalesced per gadget to one a second.
 */
@Component
class StreamPublisher implements DisposableBean {

    static final String GADGET_DATA_CHANGED = "gadget.data.changed";
    static final String BOARD_LIFECYCLE = "board.lifecycle";

    private final EventLog log;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform()
            .name("stream-coalescer").daemon().factory());
    private final Coalescer coalescer;

    StreamPublisher(EventLog log) {
        this.log = log;
        this.coalescer = new Coalescer(Duration.ofSeconds(1), Clock.systemUTC(), scheduler, this::gadgetChanged);
    }

    @EventListener
    void gadgetDataChanged(GadgetDataChanged change) {
        coalescer.offer(change.boardId() + " " + change.gadgetId());
    }

    /** After the transition commits (or at once without a transaction), so a client never reads ahead of it. */
    @TransactionalEventListener(fallbackExecution = true)
    void boardLifecycle(BoardLifecycleEvent event) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("board", Map.of("id", event.subject(), "href", "/board/" + event.subject()));
        data.put("from", event.from());
        data.put("to", event.to());
        data.put("boardVersion", event.boardVersion());
        data.put("_links", Map.of("board", Map.of("href", "/board/" + event.subject())));
        log.append(event.subject(), BOARD_LIFECYCLE, data);
    }

    private void gadgetChanged(String key) {
        String boardId = key.substring(0, key.indexOf(' '));
        String gadgetId = key.substring(key.indexOf(' ') + 1);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("gadgetInstance", Map.of("id", gadgetId, "href", "/gadgetInstance/" + gadgetId));
        data.put("_links", Map.of("data", Map.of("href", GadgetDataController.dataHref(gadgetId))));
        log.append(boardId, GADGET_DATA_CHANGED, data);
    }

    @Override
    public void destroy() {
        scheduler.shutdownNow();
    }
}
