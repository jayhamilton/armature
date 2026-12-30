package com.addf.backend.armature.help.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * The ids headings get, as the guides site gives them. The expected values were made with {@code github-slugger} 2,
 * which Docusaurus uses; all 228 headings in the two guides gave the same ids here as there when this was written.
 */
class AnchorsTest {

    @Test
    void aHeadingBecomesItsWordsInLowerCaseJoinedByHyphens() {
        Anchors anchors = new Anchors();
        assertThat(anchors.next("Who can see it?")).isEqualTo("who-can-see-it");
        assertThat(anchors.next("Change a board's layout")).isEqualTo("change-a-boards-layout");
        assertThat(anchors.next("1. TMF 630 shape")).isEqualTo("1-tmf-630-shape");
        assertThat(anchors.next("arm:activate")).isEqualTo("armactivate");
        assertThat(anchors.next("Claude Code skills: help while you build"))
                .isEqualTo("claude-code-skills-help-while-you-build");
    }

    @Test
    void markupIsReadAsTheWordsItShows() {
        Anchors anchors = new Anchors();
        assertThat(anchors.next("The **Data** tab and `fields`")).isEqualTo("the-data-tab-and-fields");
        assertThat(anchors.next("See [the guide](../x.md)")).isEqualTo("see-the-guide");
    }

    @Test
    void aRepeatedHeadingIsNumberedAndAnExplicitIdWins() {
        Anchors anchors = new Anchors();
        assertThat(anchors.next("Steps")).isEqualTo("steps");
        assertThat(anchors.next("Steps")).isEqualTo("steps-1");
        assertThat(anchors.next("Steps")).isEqualTo("steps-2");
        assertThat(anchors.next("Anything {#my-id}")).isEqualTo("my-id");
    }
}
