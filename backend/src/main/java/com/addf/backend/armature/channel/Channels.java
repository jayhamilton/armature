package com.addf.backend.armature.channel;

import java.util.regex.Pattern;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * The four outside channels (SPEC-INC-09, 09c), each an {@link OutboxChannel} with its capabilities and address
 * rule, and the in app channel. What a real connection of each needs is in {@code docs/channels/README.md}.
 */
final class Channels {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern E164 = Pattern.compile("\\+[1-9][0-9]{6,14}");
    private static final Pattern WEBHOOK = Pattern.compile("https://[A-Za-z0-9.-]+(:[0-9]{1,5})?/\\S*");

    private Channels() {
    }

    /** Email: rich HTML with a plain text part; pictures possible, buttons not. */
    @Component
    static class Email extends OutboxChannel {
        Email(Environment environment) {
            super("email", new ChannelCapabilities(false, true, true, false, 0), EMAIL.asMatchPredicate(),
                    "an email address", environment);
        }
    }

    /** SMS: one plain line and a link, in one 160 character message. */
    @Component
    static class Sms extends OutboxChannel {
        static final int MAX_LENGTH = 160;

        Sms(Environment environment) {
            super("sms", new ChannelCapabilities(false, false, false, true, MAX_LENGTH), E164.asMatchPredicate(),
                    "a phone number in international form, such as +12015550123", environment);
        }
    }

    /** Microsoft Teams: an Adaptive Card posted to an incoming webhook (or a bot, later). */
    @Component
    static class Teams extends OutboxChannel {
        Teams(Environment environment) {
            super("teams", new ChannelCapabilities(true, true, true, false, 28_000), WEBHOOK.asMatchPredicate(),
                    "an https incoming webhook address", environment);
        }
    }

    /** Slack: Block Kit posted to an incoming webhook (or an app, later). */
    @Component
    static class Slack extends OutboxChannel {
        Slack(Environment environment) {
            super("slack", new ChannelCapabilities(true, true, true, false, 40_000), WEBHOOK.asMatchPredicate(),
                    "an https incoming webhook address", environment);
        }
    }

    /** In Armature itself: the notification list. Needs no address and always delivers, so it ends every chain. */
    @Component
    static class InApp implements OutboundChannel {

        static final String ID = "inApp";

        @Override
        public String id() {
            return ID;
        }

        @Override
        public ChannelCapabilities capabilities() {
            return new ChannelCapabilities(false, true, false, false, 0);
        }

        @Override
        public java.util.Optional<String> addressProblem(String address) {
            return java.util.Optional.empty();
        }

        @Override
        public String deliver(String address, Rendering rendering) {
            return "notification list";
        }
    }
}
