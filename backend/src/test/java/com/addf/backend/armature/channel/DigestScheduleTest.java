package com.addf.backend.armature.channel;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

/** When a digest is next due (SPEC-INC-09, 09d): in the owner's zone, across a change of clocks. */
class DigestScheduleTest {

    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");

    @Test
    void aWeeklyDigestIsDueOnItsDayAtItsTimeInItsZone() {
        Digest.Schedule monday = new Digest.Schedule("week", DayOfWeek.MONDAY, LocalTime.of(8, 0), NEW_YORK);
        // Saturday Dec 26, 2026: next Monday is Dec 28, 08:00 in New York (13:00 UTC).
        assertThat(monday.next(Instant.parse("2026-12-26T14:00:00Z"))).isEqualTo(Instant.parse("2026-12-28T13:00:00Z"));
        // At 08:00 sharp on that Monday, it is next due a week later.
        assertThat(monday.next(Instant.parse("2026-12-28T13:00:00Z"))).isEqualTo(Instant.parse("2027-01-04T13:00:00Z"));
        // Before 08:00 on a Monday, it is due that day.
        assertThat(monday.next(Instant.parse("2027-01-04T12:00:00Z"))).isEqualTo(Instant.parse("2027-01-04T13:00:00Z"));
        assertThat(monday.adjective()).isEqualTo("weekly");
    }

    @Test
    void aDailyDigestKeepsItsLocalTimeAcrossAChangeOfClocks() {
        Digest.Schedule daily = new Digest.Schedule("day", null, LocalTime.of(8, 0), NEW_YORK);
        // Clocks go forward on Mar 14, 2027: 08:00 is 13:00 UTC before and 12:00 UTC after.
        assertThat(daily.next(Instant.parse("2027-03-13T14:00:00Z"))).isEqualTo(Instant.parse("2027-03-14T12:00:00Z"));
        assertThat(daily.next(Instant.parse("2027-03-12T14:00:00Z"))).isEqualTo(Instant.parse("2027-03-13T13:00:00Z"));
        assertThat(daily.adjective()).isEqualTo("daily");
    }
}
