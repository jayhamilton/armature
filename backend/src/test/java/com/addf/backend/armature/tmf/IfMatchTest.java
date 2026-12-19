package com.addf.backend.armature.tmf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.addf.backend.armature.problem.InvalidRequestException;
import com.addf.backend.armature.problem.PreconditionRequiredException;
import org.junit.jupiter.api.Test;

/** {@code If-Match} as RFC 9110 defines it, with the strong comparison. */
class IfMatchTest {

    @Test
    void anEntityTagIsTheVersionInQuotes() {
        assertThat(IfMatch.etag(5)).isEqualTo("\"5\"");
    }

    @Test
    void aListedTagMatchesAndOthersDoNot() {
        IfMatch ifMatch = IfMatch.parse("\"4\", \"5\"");
        assertThat(ifMatch.matches("\"5\"")).isTrue();
        assertThat(ifMatch.matches("\"6\"")).isFalse();
    }

    @Test
    void aWeakTagNeverMatches() {
        assertThat(IfMatch.parse("W/\"5\"").matches("\"5\"")).isFalse();
    }

    @Test
    void anAsteriskMatchesAnything() {
        IfMatch any = IfMatch.parse(" * ");
        assertThat(any.isAny()).isTrue();
        assertThat(any.matches("\"42\"")).isTrue();
    }

    @Test
    void aMissingHeaderIsAbsentAndRequiredRefusesIt() {
        assertThat(IfMatch.parse(null).isAbsent()).isTrue();
        assertThat(IfMatch.parse("  ").isAbsent()).isTrue();
        assertThatThrownBy(() -> IfMatch.required(null, "board")).isInstanceOf(PreconditionRequiredException.class);
    }

    @Test
    void anUnquotedTagIsAnInvalidRequest() {
        assertThatThrownBy(() -> IfMatch.parse("5")).isInstanceOf(InvalidRequestException.class);
    }
}
