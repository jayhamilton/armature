package com.addf.backend.armature.answer;

import java.util.Locale;

/**
 * Why a pinned answer was refreshed (SPEC-INC-09, 09c), carried on {@link PinnedAnswerRefreshed} as {@code cause}, so
 * a listener can tell a change the service pushed (worth telling the person) from a scheduled read or one they asked
 * for themselves.
 */
public enum RefreshCause {
    /** Its data source pushed a change that covers it (a webhook, or the demo scenario). */
    PUSHED,
    /** Its value was old or marked stale, and the refresher's tick read it again. */
    DUE,
    /** Someone asked ({@code arm:refresh}). */
    ASKED;

    /** As written in events: {@code pushed}, {@code due}, {@code asked}. */
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }
}
