package com.addf.backend.armature.help;

import java.util.List;

/**
 * Something that adds help pages to the catalog (SPEC-INC-06, decision 6): today the capabilities, whose pages
 * are served in the section {@link #SECTION}. Read on every lookup, so pages come and go with their
 * contributor. The help module owns this port, so it never depends on who implements it.
 */
public interface HelpPageProvider {

    /** The section contributed pages are served in: {@code /help/capabilities/<slug>}. */
    String SECTION = "capabilities";

    /** The pages, each in section {@link #SECTION} with a slug unique across providers. */
    List<HelpPage> helpPages();
}
