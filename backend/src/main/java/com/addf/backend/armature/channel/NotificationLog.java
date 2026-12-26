package com.addf.backend.armature.channel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * The notifications sent to each person, newest first, the last {@value #KEPT} per person, in memory (SPEC-INC-09,
 * decision 10): a record of what was sent, which nothing else depends on.
 */
@Component
public class NotificationLog {

    static final int KEPT = 200;

    private final Map<String, Deque<Notification>> byOwner = new ConcurrentHashMap<>();

    public void add(Notification notification) {
        Deque<Notification> kept = byOwner.computeIfAbsent(notification.ownerId(), owner -> new ArrayDeque<>());
        synchronized (kept) {
            kept.addFirst(notification);
            while (kept.size() > KEPT) {
                kept.removeLast();
            }
        }
    }

    /** A person's notifications, newest first. */
    public List<Notification> of(String ownerId) {
        Deque<Notification> kept = byOwner.getOrDefault(ownerId, new ArrayDeque<>());
        synchronized (kept) {
            return new ArrayList<>(kept);
        }
    }

    public Optional<Notification> find(String ownerId, String id) {
        return of(ownerId).stream().filter(notification -> notification.id().equals(id)).findFirst();
    }
}
