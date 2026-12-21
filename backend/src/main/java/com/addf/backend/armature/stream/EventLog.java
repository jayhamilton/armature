package com.addf.backend.armature.stream;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The server's recent stream events, in order, so a client that reconnects can be told what it missed
 * (SPEC-INC-04, decision 8). It keeps the last {@code capacity} events of all boards; a client asking
 * from before that is told to start over.
 *
 * <p>Appending and handing an event to the open streams happen under one lock, so every stream sees
 * events in id order, and a stream that opens while an event is appended either replays it or receives
 * it, never both and never neither.
 */
@Component
public class EventLog {

    private final int capacity;
    private final Deque<StreamEvent> events = new ArrayDeque<>();
    private final List<Consumer<StreamEvent>> subscribers = new ArrayList<>();
    private long lastId;

    public EventLog(@Value("${armature.stream.replay-capacity:1000}") int capacity) {
        this.capacity = capacity;
    }

    /** Records an event and hands it to every subscriber. */
    public synchronized StreamEvent append(String boardId, String name, Map<String, Object> data) {
        StreamEvent event = new StreamEvent(++lastId, boardId, name, data);
        events.addLast(event);
        if (events.size() > capacity) {
            events.removeFirst();
        }
        subscribers.forEach(subscriber -> subscriber.accept(event));
        return event;
    }

    /**
     * Subscribes to new events, first replaying the board's events after {@code lastSeen}.
     *
     * @param lastSeen the last id the client saw, or {@code null} for a new client
     * @return the events to replay, or empty when {@code lastSeen} is older than the log (the client must
     *         start over)
     */
    public synchronized Optional<List<StreamEvent>> subscribe(String boardId, Long lastSeen, Consumer<StreamEvent> subscriber) {
        subscribers.add(subscriber);
        if (lastSeen == null) {
            return Optional.of(List.of());
        }
        long oldestKept = events.isEmpty() ? lastId + 1 : events.peekFirst().id();
        if (lastSeen < oldestKept - 1 || lastSeen > lastId) {
            return Optional.empty();
        }
        return Optional.of(events.stream().filter(event -> event.id() > lastSeen && event.boardId().equals(boardId)).toList());
    }

    public synchronized void unsubscribe(Consumer<StreamEvent> subscriber) {
        subscribers.remove(subscriber);
    }

    /** The newest id handed out, so a client that starts over knows where it starts. */
    public synchronized long lastId() {
        return lastId;
    }
}
