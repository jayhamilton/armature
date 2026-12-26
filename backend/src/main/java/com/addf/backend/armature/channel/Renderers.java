package com.addf.backend.armature.channel;

import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * One renderer per channel (SPEC-INC-09, 09c), each shaping the same {@link Notice} to what its channel can carry.
 * Every rendering keeps the link home; golden files in {@code src/test/resources/channel/golden} hold what each
 * renders for the demo's notices.
 */
final class Renderers {

    private Renderers() {
    }

    /** A plain text version of any notice: the subject, the summary, a line per fact, and the link. */
    static String text(Notice notice) {
        StringBuilder text = new StringBuilder(notice.subject()).append("\n\n").append(notice.summary()).append("\n");
        if (!notice.items().isEmpty()) {
            text.append("\n");
            notice.items().forEach(item -> text.append("- ").append(item.title()).append(": ").append(item.value())
                    .append("\n"));
        }
        return text.append("\n").append(notice.link().title()).append(": ").append(notice.link().href()).append("\n")
                .toString();
    }

    /** Email: an HTML page with a table of the facts and a link, and the plain text as its other part. */
    @Component
    static class Email implements ChannelRenderer {

        @Override
        public String channel() {
            return "email";
        }

        @Override
        public Rendering render(Notice notice) {
            StringBuilder html = new StringBuilder("<!DOCTYPE html>\n<html lang=\"en\">\n<body style=\"font-family: sans-serif\">\n")
                    .append("<h1 style=\"font-size: 18px\">").append(escape(notice.subject())).append("</h1>\n")
                    .append("<p>").append(escape(notice.summary())).append("</p>\n");
            if (!notice.items().isEmpty()) {
                html.append("<table cellpadding=\"4\">\n");
                notice.items().forEach(item -> html.append("<tr><th align=\"left\">").append(escape(item.title()))
                        .append("</th><td>").append(escape(item.value())).append("</td></tr>\n"));
                html.append("</table>\n");
            }
            html.append("<p><a href=\"").append(escape(notice.link().href())).append("\">")
                    .append(escape(notice.link().title())).append("</a></p>\n</body>\n</html>\n");
            return new Rendering(notice.subject(), "text/html", html.toString(), text(notice));
        }

        private static String escape(String text) {
            return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
        }
    }

    /**
     * SMS: the subject and the facts on one line, then the link, in one message ({@value Channels.Sms#MAX_LENGTH}
     * characters). The line is cut to fit; the link is never cut.
     */
    @Component
    static class Sms implements ChannelRenderer {

        @Override
        public String channel() {
            return "sms";
        }

        @Override
        public Rendering render(Notice notice) {
            String link = " " + notice.link().href();
            String line = notice.items().isEmpty() ? notice.subject() + ": " + notice.summary()
                    : notice.subject() + ": " + String.join("; ", notice.items().stream()
                            .map(item -> item.title() + " " + item.value()).toList()) + ".";
            int room = Channels.Sms.MAX_LENGTH - link.length();
            if (line.length() > room) {
                line = line.substring(0, Math.max(0, room - 1)).stripTrailing() + "\u2026";
            }
            String body = line + link;
            return new Rendering(null, "text/plain", body, body);
        }
    }

    /** Microsoft Teams: an Adaptive Card 1.5 in a message, the facts as a fact set and the link as a button. */
    @Component
    static class Teams implements ChannelRenderer {

        private final JsonMapper json;

        Teams(JsonMapper json) {
            this.json = json;
        }

        @Override
        public String channel() {
            return "teams";
        }

        @Override
        public Rendering render(Notice notice) {
            ObjectNode card = json.createObjectNode();
            card.put("type", "AdaptiveCard");
            card.put("$schema", "http://adaptivecards.io/schemas/adaptive-card.json");
            card.put("version", "1.5");
            ArrayNode body = card.putArray("body");
            body.addObject().put("type", "TextBlock").put("text", notice.subject()).put("weight", "Bolder")
                    .put("size", "Medium").put("wrap", true);
            body.addObject().put("type", "TextBlock").put("text", notice.summary()).put("wrap", true);
            if (!notice.items().isEmpty()) {
                ArrayNode facts = body.addObject().put("type", "FactSet").putArray("facts");
                notice.items().forEach(item -> facts.addObject().put("title", item.title()).put("value", item.value()));
            }
            card.putArray("actions").addObject().put("type", "Action.OpenUrl").put("title", notice.link().title())
                    .put("url", notice.link().href());
            ObjectNode message = json.createObjectNode().put("type", "message");
            message.putArray("attachments").addObject()
                    .put("contentType", "application/vnd.microsoft.card.adaptive").set("content", card);
            return new Rendering(null, "application/json", json.writeValueAsString(message), text(notice));
        }
    }

    /** Slack: Block Kit, a header, the summary, the facts as fields (ten at most), and the link as a button. */
    @Component
    static class Slack implements ChannelRenderer {

        static final int MAX_FIELDS = 10;

        private final JsonMapper json;

        Slack(JsonMapper json) {
            this.json = json;
        }

        @Override
        public String channel() {
            return "slack";
        }

        @Override
        public Rendering render(Notice notice) {
            ObjectNode message = json.createObjectNode().put("text", notice.subject() + ": " + notice.summary());
            ArrayNode blocks = message.putArray("blocks");
            blocks.addObject().put("type", "header").putObject("text").put("type", "plain_text")
                    .put("text", notice.subject());
            blocks.addObject().put("type", "section").putObject("text").put("type", "mrkdwn")
                    .put("text", escape(notice.summary()));
            if (!notice.items().isEmpty()) {
                ArrayNode fields = blocks.addObject().put("type", "section").putArray("fields");
                notice.items().stream().limit(MAX_FIELDS).forEach(item -> fields.addObject().put("type", "mrkdwn")
                        .put("text", "*" + escape(item.title()) + "*\n" + escape(item.value())));
            }
            blocks.addObject().put("type", "actions").putArray("elements").addObject().put("type", "button")
                    .put("url", notice.link().href()).putObject("text").put("type", "plain_text")
                    .put("text", notice.link().title());
            return new Rendering(null, "application/json", json.writeValueAsString(message), text(notice));
        }

        /** Slack's mrkdwn needs only these escaped. */
        private static String escape(String text) {
            return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }
    }

    /** In app: the plain text, as the notification list shows it. */
    @Component
    static class InApp implements ChannelRenderer {

        @Override
        public String channel() {
            return Channels.InApp.ID;
        }

        @Override
        public Rendering render(Notice notice) {
            String text = text(notice);
            return new Rendering(notice.subject(), "text/plain", text, text);
        }
    }
}
