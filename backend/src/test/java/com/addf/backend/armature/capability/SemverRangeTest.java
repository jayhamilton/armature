package com.addf.backend.armature.capability;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The ranges {@code engines.armature} may use, checked against versions the npm way. */
class SemverRangeTest {

    @Test
    void caretKeepsTheLeftMostNonZeroNumber() {
        assertThat(includes("^1.0.0", "1.4.2")).isTrue();
        assertThat(includes("^1.2.0", "1.1.9")).isFalse();
        assertThat(includes("^1.0.0", "2.0.0")).isFalse();
        assertThat(includes("^0.2.0", "0.2.5")).isTrue();
        assertThat(includes("^0.2.0", "0.3.0")).isFalse();
    }

    @Test
    void tildeExactComparatorsAndWildcards() {
        assertThat(includes("~1.2.0", "1.2.9")).isTrue();
        assertThat(includes("~1.2.0", "1.3.0")).isFalse();
        assertThat(includes("1.0.0", "1.0.0")).isTrue();
        assertThat(includes("1.0.0", "1.0.1")).isFalse();
        assertThat(includes(">=1.0.0 <2.0.0", "1.9.9")).isTrue();
        assertThat(includes(">=1.0.0 <2.0.0", "2.0.0")).isFalse();
        assertThat(includes("1.x", "1.7.0")).isTrue();
        assertThat(includes("1.2.x", "1.3.0")).isFalse();
        assertThat(includes("*", "9.9.9")).isTrue();
    }

    @Test
    void aPreReleaseSortsBeforeItsRelease() {
        assertThat(SemanticVersion.parse("1.0.0-beta.1").orElseThrow())
                .isLessThan(SemanticVersion.parse("1.0.0").orElseThrow());
        assertThat(SemanticVersion.parse("1.0").isEmpty()).isTrue();
        assertThat(SemverRange.parse("about one").isEmpty()).isTrue();
    }

    private static boolean includes(String range, String version) {
        return SemverRange.parse(range).orElseThrow().includes(SemanticVersion.parse(version).orElseThrow());
    }
}
