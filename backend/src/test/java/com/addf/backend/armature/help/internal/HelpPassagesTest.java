package com.addf.backend.armature.help.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.addf.backend.armature.help.HelpPage;
import com.addf.backend.armature.help.HelpPassage;
import org.junit.jupiter.api.Test;

class HelpPassagesTest {

    @Test
    void aPageIsSplitAtItsHeadingsWithItsTitleFromFrontMatter() {
        HelpPage page = HelpPage.parse("tasks", "share-a-board", """
                ---
                title: Share a board
                description: Let someone else see or change a board.
                ---

                # Share a board

                Opening words.

                ## Steps

                1. Open the board.

                ## Rules

                One role per person.

                ### Owners

                Owners can share.

                ## Related topics

                - [Roles](../concepts/roles.md)
                """);

        List<HelpPassage> passages = HelpPassages.of(page);

        assertThat(passages).extracting(HelpPassage::key).containsExactly("tasks/share-a-board",
                "tasks/share-a-board#steps", "tasks/share-a-board#rules", "tasks/share-a-board#owners");
        assertThat(passages.getFirst().description()).isEqualTo("Let someone else see or change a board.");
        assertThat(passages.getFirst().text()).isEqualTo("Opening words.");
        assertThat(passages.get(1).description()).isEmpty();
        assertThat(passages.get(3).heading()).isEqualTo("Share a board > Rules > Owners");
        assertThat(passages.get(3).href()).isEqualTo("/help/tasks/share-a-board#owners");
        assertThat(passages).allMatch(passage -> passage.guide().equals(HelpPassage.USER_GUIDE));
    }

    @Test
    void withNoTitleTheFirstHeadingIsTheTitleAndSiblingsDoNotNest() {
        HelpPage page = HelpPage.parse("gadgets", "bar-chart", """
                ## Bar Chart

                Bars.

                ### Configuration

                - Title

                ### Data Source

                A dataset.
                """);

        List<HelpPassage> passages = HelpPassages.of(page);

        assertThat(passages).extracting(HelpPassage::title).containsOnly("Bar Chart");
        assertThat(passages).extracting(HelpPassage::heading).containsExactly("Bar Chart",
                "Bar Chart > Configuration", "Bar Chart > Data Source");
    }

    @Test
    void aHeadingInsideCodeIsTextAndTheDeveloperGuideIsMarked() {
        HelpPage page = HelpPage.parse("developer", "x", """
                ---
                title: X
                ---

                ## Run it

                ```bash
                # not a heading
                ./mvnw test
                ```
                """);

        List<HelpPassage> passages = HelpPassages.of(page);

        assertThat(passages).singleElement().satisfies(passage -> {
            assertThat(passage.text()).contains("# not a heading");
            assertThat(passage.guide()).isEqualTo(HelpPassage.DEVELOPER_GUIDE);
        });
    }
}
