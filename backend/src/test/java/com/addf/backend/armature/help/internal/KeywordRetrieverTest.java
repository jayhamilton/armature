package com.addf.backend.armature.help.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import com.addf.backend.armature.help.HelpPage;
import com.addf.backend.armature.help.HelpPageProvider;
import com.addf.backend.armature.help.HelpRetriever.Ranked;
import org.junit.jupiter.api.Test;

/** Keyword ranking over the real guides (SPEC-INC-18, 18a). */
class KeywordRetrieverTest {

    private final KeywordRetriever keyword = HelpFixtures.keyword();

    private List<String> top(String question, int limit) {
        return keyword.retrieve(question, limit).stream().map(ranked -> ranked.passage().key()).toList();
    }

    @Test
    void aProblemNamedByItsTypeOrCodeComesFirst() {
        assertThat(top("I got https://jayhamilton.github.io/armature/problems/board-read-only", 1))
                .containsExactly("problems/board-read-only#what-happened");
        assertThat(top("what is arm-share-409-already-shared about", 1))
                .containsExactly("problems/already-shared#what-happened");
    }

    @Test
    void aSettingsTabOrAGadgetTypeNamedExactlyComesFirst() {
        assertThat(top("what goes on the Endpoints tab", 1)).containsExactly("settings/endpoints");
        assertThat(top("the bar chart gadget", 1)).containsExactly("gadgets/bar-chart");
    }

    @Test
    void theFormsOfAWordAndTheGuidesSynonymsMatch() {
        assertThat(top("sharing boards", 3)).anyMatch(key -> key.startsWith("tasks/share-a-board"));
        assertThat(top("how do I remove a widget from a dashboard", 3))
                .contains("tasks/move-or-remove-a-gadget#remove-a-gadget");
    }

    @Test
    void theUserGuideComesBeforeTheDeveloperGuideAndNothingMatchesNothing() {
        List<Ranked> theme = keyword.retrieve("theme", 5);
        assertThat(theme.getFirst().passage().guide()).isEqualTo("user");
        assertThat(keyword.retrieve("who won the world cup", 3)).isEmpty();
        assertThat(keyword.retrieve("", 3)).isEmpty();
    }

    @Test
    void aCapabilitysPagesAreFoundWhileItContributesThem() {
        List<HelpPage> contributed = new ArrayList<>();
        HelpPageProvider provider = () -> List.copyOf(contributed);
        KeywordRetriever withCapabilities = new KeywordRetriever(
                new CompositeHelpCatalog(new ClasspathHelpCatalog(), new DeveloperGuideCatalog(), List.of(provider)));
        assertThat(withCapabilities.retrieve("zorbulator", 3)).isEmpty();

        contributed.add(HelpPage.parse(HelpPageProvider.SECTION, "demo-zorbulator", """
                ---
                title: The zorbulator
                ---

                The zorbulator counts things.
                """));

        assertThat(withCapabilities.retrieve("zorbulator", 3)).extracting(ranked -> ranked.passage().key())
                .containsExactly("capabilities/demo-zorbulator");
    }
}
