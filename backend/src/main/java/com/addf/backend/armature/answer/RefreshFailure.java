package com.addf.backend.armature.answer;

/**
 * Why a pinned answer's last refresh failed: the problem it ran into, as the problem's {@code type} slug,
 * {@code title}, and {@code detail} (RFC 9457), so a client can show it and link its help page.
 */
public record RefreshFailure(String type, String title, String detail) {
}
