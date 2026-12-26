package com.addf.backend.armature.channel;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;

/**
 * A board sent to its owner on a schedule (SPEC-INC-09, 09d): the plan's "Monday digest of a board posted to Teams and
 * email". Built as the owner when it is sent, so it shows what they may read then.
 *
 * @param channels the channels to send it on, each at the owner's address for it; empty means the owner's chain
 * @param nextRun when it is next due
 * @param lastRun how the last sending went, or {@code null} before the first
 */
@AggregateRoot
public record Digest(@Identity String id, String ownerId, String organizationId, String boardId, Schedule schedule,
        List<String> channels, Instant creationDate, Instant nextRun, Run lastRun) {

    public Digest {
        channels = List.copyOf(channels);
    }

    /** The same digest after a sending: when it went, how, and when it is next due. */
    public Digest ran(Run run) {
        return new Digest(id, ownerId, organizationId, boardId, schedule, channels, creationDate,
                schedule.next(run.at()), run);
    }

    /**
     * When: every week on {@code day} at {@code time}, or every day at {@code time}, in {@code zone}.
     *
     * @param every {@code week} or {@code day}
     * @param day for a weekly digest, such as {@code MONDAY}; ignored for a daily one
     */
    public record Schedule(String every, DayOfWeek day, LocalTime time, ZoneId zone) {

        public static final String WEEK = "week";
        public static final String DAY = "day";

        /** The first time after {@code after} that this schedule names. */
        public Instant next(Instant after) {
            ZonedDateTime from = after.atZone(zone);
            ZonedDateTime candidate = from.with(time).withSecond(0).withNano(0);
            if (WEEK.equals(every)) {
                candidate = candidate.with(TemporalAdjusters.nextOrSame(day));
                if (!candidate.isAfter(from)) {
                    candidate = candidate.plusWeeks(1);
                }
            } else if (!candidate.isAfter(from)) {
                candidate = candidate.plusDays(1);
            }
            return candidate.toInstant();
        }

        /** {@code weekly} or {@code daily}, as the subject line says it. */
        public String adjective() {
            return WEEK.equals(every) ? "weekly" : "daily";
        }
    }

    /**
     * One sending.
     *
     * @param outcome {@code sent}, or {@code skipped} with why
     * @param notification the notification it became, or {@code null} when skipped
     */
    public record Run(Instant at, String outcome, String notification) {
    }
}
