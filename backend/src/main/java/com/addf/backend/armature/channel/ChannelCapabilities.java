package com.addf.backend.armature.channel;

/**
 * What a channel can carry (plan, "Channel capabilities drive degradation"), so a renderer shapes the same notice into
 * an interactive card on Teams, a page with a table by email, and one line and a link by SMS.
 *
 * @param interactive buttons or actions in the message
 * @param rich formatting, tables, headings
 * @param image pictures in the message
 * @param plainText plain text only
 * @param maxLength the longest message it takes, in characters, or 0 for no limit that matters here
 */
public record ChannelCapabilities(boolean interactive, boolean rich, boolean image, boolean plainText, int maxLength) {
}
