package com.addf.backend.armature.capability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

/** What each operator of a {@code when} clause does (SPEC-INC-06, decision 4), and what is refused. */
class WhenClauseTest {

    private static final Map<String, Object> DOWN = Map.of("gadget.type", "ConnectionHealthGadget", "data.value", "Down",
            "data.count", 3, "board.locked", false);

    @Test
    void comparesKeysWithBareQuotedAndNumberLiterals() {
        assertThat(holds("gadget.type == ConnectionHealthGadget")).isTrue();
        assertThat(holds("data.value == 'Down'")).isTrue();
        assertThat(holds("data.value == \"Up\"")).isFalse();
        assertThat(holds("data.value != Up")).isTrue();
        assertThat(holds("data.count == 3.0")).isTrue();
        assertThat(holds("data.missing == Down")).isFalse();
        assertThat(holds("data.missing != Down")).isTrue();
    }

    @Test
    void combinesWithAndOrNotAndParentheses() {
        assertThat(holds("gadget.type == ConnectionHealthGadget && data.value == Down")).isTrue();
        assertThat(holds("gadget.type == TableComponent || data.value == Down")).isTrue();
        assertThat(holds("!(data.value == Down)")).isFalse();
        assertThat(holds("data.value == Up || data.count == 3 && gadget.type == ConnectionHealthGadget")).isTrue();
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
        for (String broken : new String[] { "", "gadget.type ==", "(data.value == Down", "data.value == Down)",
                "&& data.value", "data.value = Down", "'Down' == data.value", "data.value == 'Down" }) {
            assertThatThrownBy(() -> WhenClause.parse(broken)).as(broken).isInstanceOf(WhenClause.InvalidClauseException.class);
        }
    }

    private static boolean holds(String clause) {
        return WhenClause.parse(clause).holds(DOWN);
    }
}
