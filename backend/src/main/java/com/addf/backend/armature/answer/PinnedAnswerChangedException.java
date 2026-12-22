package com.addf.backend.armature.answer;

/**
 * A pinned answer was saved from a version that is no longer the stored one: something else changed it
 * first (for example, two refreshes starting at once). The one that lost simply does not happen.
 */
public class PinnedAnswerChangedException extends RuntimeException {

    public PinnedAnswerChangedException(String id) {
        super("Pinned answer " + id + " changed since it was read.");
    }
}
