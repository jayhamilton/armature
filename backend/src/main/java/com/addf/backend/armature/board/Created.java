package com.addf.backend.armature.board;

/**
 * What a create returns: the result, and whether this call made it. A create repeated with the id it
 * used before makes nothing and answers {@code 200} with what exists, instead of {@code 201}.
 */
public record Created<T>(T value, boolean isNew) {
}
