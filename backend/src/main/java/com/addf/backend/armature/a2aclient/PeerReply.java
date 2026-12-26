package com.addf.backend.armature.a2aclient;

import tools.jackson.databind.JsonNode;

/**
 * What a peer agent answered: its task's state, the first data part of its artifacts (or of its reply message), and
 * its text.
 *
 * @param data the first data part found, or null
 * @param text the task's status message or the reply's text, or null
 */
public record PeerReply(String state, JsonNode data, String text) {
}
