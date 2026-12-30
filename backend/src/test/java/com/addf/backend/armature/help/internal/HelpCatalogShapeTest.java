package com.addf.backend.armature.help.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.addf.backend.armature.help.HelpPage;
import com.addf.backend.armature.help.HelpPassage;
import org.junit.jupiter.api.Test;

/**
 * Every page in the two guides is one the assistant can find and cite (SPEC-INC-18, 18a): it has a title, at least one
 * passage, and no two of its sections share an id.
 */
class HelpCatalogShapeTest {

    @Test
    void everyPageHasATitleAPassageAndSectionsWithTheirOwnIds() {
        List<HelpPage> pages = HelpFixtures.catalog().pages();
        assertThat(pages).hasSizeGreaterThan(120);
        for (HelpPage page : pages) {
            List<HelpPassage> passages = HelpPassages.of(page);
            assertThat(passages).as(page.section() + "/" + page.slug() + " has a passage").isNotEmpty();
            assertThat(passages).as("its title").allMatch(passage -> !passage.title().isBlank()
                    && !passage.title().equals(page.slug()));
            Set<String> keys = new HashSet<>();
            passages.forEach(passage -> assertThat(keys.add(passage.key())).as("unique " + passage.key()).isTrue());
        }
    }
}
