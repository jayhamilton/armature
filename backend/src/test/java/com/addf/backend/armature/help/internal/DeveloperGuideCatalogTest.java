package com.addf.backend.armature.help.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.addf.backend.armature.help.HelpPage;
import org.junit.jupiter.api.Test;

/** The developer guide as help pages, its MDX read as markdown (SPEC-INC-18, 18a). */
class DeveloperGuideCatalogTest {

    private final DeveloperGuideCatalog guide = new DeveloperGuideCatalog();

    @Test
    void everyPageIsServedByItsFileNameAndKeepsItsPlaceOnTheSite() {
        assertThat(guide.pagesInOrder()).extracting(HelpPage::slug).contains("write-a-capability",
                "run-armature-locally", "overview").doesNotContain("run-backend", "link-rule");
        assertThat(guide.page("write-a-capability")).get().satisfies(page ->
                assertThat(page.frontMatter()).containsEntry("path", "developer/extend/write-a-capability"));
        assertThat(guide.page("index")).get().satisfies(page ->
                assertThat(page.frontMatter()).containsEntry("path", "developer/"));
        assertThat(guide.page("../secrets")).isEmpty();
    }

    @Test
    void aSharedSnippetIsReadInPlaceAndTagsGo() {
        HelpPage run = guide.page("run-armature-locally").orElseThrow();
        assertThat(run.body()).doesNotContain("import RunBackend").doesNotContain("<RunBackend")
                .contains("mvnw");

        HelpPage index = guide.page("index").orElseThrow();
        assertThat(index.body()).doesNotContain("<div").doesNotContain("className")
                .contains("Capability · the extension");
    }

    @Test
    void anImportIsFoundRelativeToThePageThatMakesIt() {
        assertThat(DeveloperGuideCatalog.normalize("extend/a.mdx", "../_snippets/b.mdx")).isEqualTo("_snippets/b.mdx");
        assertThat(DeveloperGuideCatalog.normalize("a.mdx", "./c.mdx")).isEqualTo("c.mdx");
    }
}
