package com.addf.backend.armature.help.internal;

import java.util.List;

import com.addf.backend.armature.help.HelpCatalog;

/** The real catalog (the repository's pages and the developer guide), without Spring. */
final class HelpFixtures {

    private HelpFixtures() {
    }

    static HelpCatalog catalog() {
        return new CompositeHelpCatalog(new ClasspathHelpCatalog(), new DeveloperGuideCatalog(), List.of());
    }

    static KeywordRetriever keyword() {
        return new KeywordRetriever(catalog());
    }
}
