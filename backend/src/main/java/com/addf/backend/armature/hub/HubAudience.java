package com.addf.backend.armature.hub;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * Who may be told about one family of events, and how such an event looks as a CloudEvent (SPEC-INC-09, 09b,
 * decision 7).
 *
 * <h2>Pattern</h2>
 * Strategy with registry: {@link HubDeliverer} finds the audience for an event by its class.
 *
 * <h2>Principle</h2>
 * Open/Closed: a new family of events reaches the hub with a new audience, and no change to the deliverer.
 *
 * <h2>Why here</h2>
 * Whether a subscriber may see an event is the same question the REST API answers for the thing it is about (a board
 * they may read, a pinned answer of their own), and only the module that owns the thing can answer it.
 *
 * <h2>How to extend</h2>
 * Add a {@code @Component} implementing this for the event's type, list the type's schema and catalog page, and add
 * it to the AsyncAPI document (the {@code armature-add-event} skill).
 *
 * <h2>See also</h2>
 * {@code docs/api/hub.md}, {@code contracts/asyncapi/armature.asyncapi.yaml}.
 *
 * @param <E> the events it answers for
 */
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "Strategy", doc = "docs/patterns/strategy-registry.md")
@SolidPrinciple(value = Principle.OPEN_CLOSED, note = "A new event family is a new audience.")
public interface HubAudience<E> {

    /** The events this audience answers for (a class or an interface they share). */
    Class<E> events();

    /** Every type it can deliver, such as {@code dev.armature.board.published}, so a subscription can be checked. */
    java.util.Set<String> types();

    /** The event's stable type. */
    String type(E event);

    /** The event's own id, which becomes the CloudEvent's id and the webhook's id. */
    String id(E event);

    /** The CloudEvent {@code source}, such as {@code /armature/board}. */
    String source();

    /** The thing the event is about: the CloudEvent {@code subject}. */
    String subject(E event);

    /** Whether {@code subscriber} may be told about this event, asked as them, now. */
    boolean reaches(E event, Actor subscriber);
}
