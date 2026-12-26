package com.addf.backend.armature.capability;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.addf.backend.armature.agent.AssistantAsked;
import com.addf.backend.armature.answer.PinnedAnswerFact;
import com.addf.backend.armature.board.BoardLifecycleEvent;
import com.addf.backend.armature.stream.BoardStreamOpened;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Turns what happens in Armature into activation events (SPEC-INC-06, 06b, decision 8): {@code onStartup} when
 * the application is ready, or when a capability that asks for it is registered later; {@code onBoardOpen} when
 * someone opens a board's event stream; {@code onAsk} and {@code onAsk:<word>} when the assistant is asked, the
 * word matched whole and in any case. The implicit {@code onDataSource:} is {@link CapabilityGuard}'s, and
 * {@code onCommand:} arrives with commands (06c). Since SPEC-INC-09, {@code onEvent:<type>} when an in process
 * event of that type is published: a capability's service event received by webhook ({@link CapabilityEventReceived},
 * its service's type, such as {@code connection.degraded}), or one of Armature's own domain events (its type, such
 * as {@code dev.armature.board.published}). Each event activates every inactive capability that lists it; one that
 * fails is {@code FAILED}, with why, and the event goes on to the others.
 */
@Component
class ActivationEvents {

    private static final Logger log = LoggerFactory.getLogger(ActivationEvents.class);
    private static final Pattern WORDS = Pattern.compile("[^\\p{L}\\p{N}-]+");

    private final CapabilityRegistry registry;
    private final AtomicBoolean ready = new AtomicBoolean();

    ActivationEvents(CapabilityRegistry registry) {
        this.registry = registry;
    }

    @EventListener(ApplicationReadyEvent.class)
    void startup() {
        ready.set(true);
        activate("onStartup"::equals);
    }

    @EventListener
    void registered(CapabilityStateChanged change) {
        if (ready.get() && change.previous() == null && change.state() != null) {
            registry.find(change.capabilityId())
                    .filter(capability -> capability.manifest().activationEvents().contains("onStartup"))
                    .ifPresent(capability -> activate(capability.id()));
        }
    }

    @EventListener
    void boardOpened(BoardStreamOpened opened) {
        activate("onBoardOpen"::equals);
    }

    @EventListener
    void asked(AssistantAsked asked) {
        Set<String> words = asked.question() == null ? Set.of()
                : WORDS.splitAsStream(asked.question().toLowerCase(Locale.ROOT)).filter(word -> !word.isBlank())
                        .collect(Collectors.toSet());
        activate(event -> event.equals("onAsk")
                || event.startsWith("onAsk:") && words.contains(event.substring("onAsk:".length()).toLowerCase(Locale.ROOT)));
    }

    @EventListener
    void serviceEvent(CapabilityEventReceived received) {
        onEvent(received.eventType());
        onEvent(received.type());
    }

    @EventListener
    void boardEvent(BoardLifecycleEvent event) {
        onEvent(event.type());
    }

    @EventListener
    void answerEvent(PinnedAnswerFact event) {
        onEvent(event.type());
    }

    private void onEvent(String type) {
        activate(("onEvent:" + type)::equals);
    }

    private void activate(Predicate<String> listens) {
        registry.capabilities().stream()
                .filter(capability -> capability.state() instanceof CapabilityState.Inactive)
                .filter(capability -> capability.manifest().activationEvents().stream().anyMatch(listens))
                .forEach(capability -> activate(capability.id()));
    }

    private void activate(String capabilityId) {
        try {
            registry.activateIfInactive(capabilityId);
        } catch (RuntimeException failed) {
            // An event never fails for the person whose action raised it: the capability shows why it failed.
            log.warn("Activating capability {} failed", capabilityId, failed);
        }
    }
}
