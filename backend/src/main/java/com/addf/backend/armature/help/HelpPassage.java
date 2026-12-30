package com.addf.backend.armature.help;

import java.util.List;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * One section of a help page, the unit the assistant searches and cites (SPEC-INC-18, 18a): a page is split at its
 * {@code ##} and {@code ###} headings, so an answer can link the exact section that answers a question instead of a
 * whole page.
 *
 * @param section the catalog section of its page, such as {@code tasks} or {@code developer}
 * @param slug its page's slug within the section
 * @param title its page's title
 * @param headings the headings above this passage within the page, outermost first; empty for the page's opening
 * @param anchor the id the guides site gives the passage's heading, such as {@code who-can-see-it}; empty for the
 *        page's opening
 * @param description the page's description, given only on the page's opening passage, or empty
 * @param text the passage's markdown, without its heading
 * @param guide {@code user} or {@code developer}
 */
@ValueObject
public record HelpPassage(String section, String slug, String title, List<String> headings, String anchor,
        String description, String text, String guide) {

    /** The guide for people who use Armature. */
    public static final String USER_GUIDE = "user";
    /** The guide for people who build on Armature. */
    public static final String DEVELOPER_GUIDE = "developer";

    public HelpPassage {
        headings = List.copyOf(headings);
        anchor = anchor == null ? "" : anchor;
        description = description == null ? "" : description;
    }

    /** {@code section/slug}, the page this passage belongs to. */
    public String page() {
        return section + "/" + slug;
    }

    /** {@code section/slug#anchor}, or just the page for its opening: what the evaluation and citations name. */
    public String key() {
        return anchor.isEmpty() ? page() : page() + "#" + anchor;
    }

    /** Where this deployment serves the passage: {@code /help/<section>/<slug>#<anchor>}. */
    public String href() {
        return "/help/" + key();
    }

    /** The passage's place in its page, such as {@code Share a board > Rules}. */
    public String heading() {
        return headings.isEmpty() ? title : title + " > " + String.join(" > ", headings);
    }
}
