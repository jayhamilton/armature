package com.addf.backend.armature.channel;

import java.util.List;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * What Armature tells a person, before any channel has shaped it (SPEC-INC-09, 09c): a subject, a sentence, a few
 * facts, and the link home. A channel never adds facts and never drops the link (plan: "every message links home").
 *
 * @param kind what it is about, such as {@code answer.changed} or {@code digest}
 * @param items the facts, each a title and a one line value, in order
 * @param link the live board or pinned answer it is about
 */
@ValueObject
public record Notice(String kind, Urgency urgency, String subject, String summary, List<Item> items, Link link) {

    public Notice {
        items = List.copyOf(items);
    }

    /** How soon the person should know. */
    public enum Urgency {
        NORMAL, URGENT
    }

    /** One fact: a title (a gadget's, say) and its value now, as one line. */
    public record Item(String title, String value) {
    }

    /** The way home: an absolute address and what it opens. */
    public record Link(String href, String title) {
    }
}
