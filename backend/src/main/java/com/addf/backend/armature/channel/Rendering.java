package com.addf.backend.armature.channel;

/**
 * A notice shaped for one channel: what would be sent, exactly.
 *
 * @param subject the subject line, for a channel that has one (email), else {@code null}
 * @param mediaType the body's media type, such as {@code text/html} or {@code application/json}
 * @param body the message as the channel sends it
 * @param text a plain text version, for previews and for clients that show no rich content
 */
public record Rendering(String subject, String mediaType, String body, String text) {
}
