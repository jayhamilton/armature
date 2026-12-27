package com.addf.backend.armature.capability;

import java.util.ArrayList;
import java.util.List;

import com.addf.backend.armature.help.HelpPage;

/**
 * A {@code SKILL.md} in the open Agent Skills format: front matter with a name and a description, then the steps.
 * Armature uses the text alone; a skill's scripts and other files are not read (ADR-0035).
 */
record SkillDocument(String name, String description, String body) {

    /** The most steps a skill may have, in characters: they take room in every prompt they are given to. */
    static final int MAX_BODY = 3_000;
    private static final int MAX_DESCRIPTION = 1_024;

    static SkillDocument of(String markdown) {
        HelpPage page = HelpPage.parse("skills", "skill", markdown);
        return new SkillDocument(page.frontMatter().getOrDefault("name", ""),
                page.frontMatter().getOrDefault("description", ""), page.body().strip());
    }

    /** What is wrong with it, given the name the manifest gives it. */
    List<String> problems(String expectedName) {
        List<String> problems = new ArrayList<>();
        if (!name.equals(expectedName)) {
            problems.add("needs front matter whose name is '" + expectedName + "', as the manifest names it.");
        }
        if (description.isBlank() || description.length() > MAX_DESCRIPTION) {
            problems.add("needs front matter with a description of 1 to " + MAX_DESCRIPTION + " characters.");
        }
        if (body.isEmpty() || body.length() > MAX_BODY) {
            problems.add("needs steps of 1 to " + MAX_BODY + " characters after the front matter.");
        }
        return problems;
    }
}
