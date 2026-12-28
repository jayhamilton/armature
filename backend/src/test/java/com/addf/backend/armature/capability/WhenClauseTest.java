package com.addf.backend.armature.capability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

/** What each operator of a {@code when} clause does (SPEC-INC-06, decision 4), and what is refused. */
class WhenClauseTest {

    private static final Map<String, Object> SLOW = Map.of("gadget.type", "SiteHealthGadget", "data.value", "Slow",
            "data.count", 3, "board.locked", false);

    @Test
    void comparesKeysWithBareQuotedAndNumberLiterals() {
        assertThat(holds("gadget.type == SiteHealthGadget")).isTrue();
        assertThat(holds("data.value == 'Slow'")).isTrue();
        assertThat(holds("data.value == \"Up\"")).isFalse();
        assertThat(holds("data.value != Up")).isTrue();
        assertThat(holds("data.count == 3.0")).isTrue();
        assertThat(holds("data.missing == Slow")).isFalse();
        assertThat(holds("data.missing != Slow")).isTrue();
    }

    @Test
    void combinesWithAndOrNotAndParentheses() {
        assertThat(holds("gadget.type == SiteHealthGadget && data.value == Slow")).isTrue();
        assertThat(holds("gadget.type == TableComponent || data.value == Slow")).isTrue();
        assertThat(holds("!(data.value == Slow)")).isFalse();
        assertThat(holds("data.value == Up || data.count == 3 && gadget.type == SiteHealthGadget")).isTrue();
        assertThat(holds("(data.value == Up || data.count == 3) && gadget.type == TableComponent")).isFalse();
    }

    @Test
    void aKeyAloneIsTrueWhenItHasAValue() {
        assertThat(holds("data.value")).isTrue();
        assertThat(holds("data.missing")).isFalse();
        assertThat(holds("board.locked")).isFalse();
        assertThat(holds("!board.locked")).isTrue();
    }

    @Test
    void refusesWhatItCannotRead() {
        for (String broken : new String[] { "", "gadget.type ==", "(data.value == Slow", "data.value == Slow)",
                "&& data.value", "data.value = Slow", "'Slow' == data.value", "data.value == 'Slow" }) {
            assertThatThrownBy(() -> WhenClause.parse(broken)).as(broken).isInstanceOf(WhenClause.InvalidClauseException.class);
        }
    }

    private static boolean holds(String clause) {
        return WhenClause.parse(clause).holds(SLOW);
    }
}
