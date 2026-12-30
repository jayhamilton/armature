package com.addf.backend.armature.help.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.addf.backend.armature.help.HelpPage;
import com.addf.backend.armature.help.HelpPassage;

/**
 * Splits a help page into passages at its {@code ##} and {@code ###} headings (SPEC-INC-18, 18a). What comes before
 * the first of them is the page's opening. A page's title is its {@code title} front matter, or else its first heading,
 * which then opens the page rather than starting a section of it (gadget and Settings tab pages start with {@code ##}).
 * Headings inside code blocks are text. Sections that only list links ({@code Related topics}, {@code See also}) and
 * sections with no text of their own are left out.
 */
public final class HelpPassages {

    private static final Pattern HEADING = Pattern.compile("^(#{1,3})\\s+(.+?)\\s*#*\\s*$");
    private static final Set<String> LINKS_ONLY = Set.of("related topics", "see also");

    private HelpPassages() {
    }

    public static List<HelpPassage> of(HelpPage page) {
        String guide = "developer".equals(page.section()) ? HelpPassage.DEVELOPER_GUIDE : HelpPassage.USER_GUIDE;
        String description = page.frontMatter().getOrDefault("description", "");
        String title = page.frontMatter().get("title");
        boolean titleFromHeading = title == null || title.isBlank();

        Anchors anchors = new Anchors();
        List<HelpPassage> passages = new ArrayList<>();
        List<String> headings = new ArrayList<>();
        List<Integer> levels = new ArrayList<>();
        String anchor = "";
        StringBuilder text = new StringBuilder();
        boolean inCode = false;
        boolean opening = true;
        for (String line : page.body().split("\n", -1)) {
            if (line.stripLeading().startsWith("```") || line.stripLeading().startsWith("~~~")) {
                inCode = !inCode;
                text.append(line).append('\n');
                continue;
            }
            Matcher heading = inCode ? null : HEADING.matcher(line);
            if (heading == null || !heading.matches()) {
                text.append(line).append('\n');
                continue;
            }
            int level = heading.group(1).length();
            String words = Anchors.plain(heading.group(2));
            String id = anchors.next(heading.group(2));
            if (titleFromHeading && title == null) {
                title = words;
                continue;
            }
            if (level == 1 && opening) {
                // The page's own title as its first line: part of the opening, not a section.
                continue;
            }
            add(passages, page, title, headings, anchor, opening ? description : "", text, guide);
            opening = false;
            text.setLength(0);
            while (!levels.isEmpty() && levels.getLast() >= level) {
                levels.removeLast();
                headings.removeLast();
            }
            levels.add(level);
            headings.add(words);
            anchor = id;
        }
        add(passages, page, title, headings, anchor, opening ? description : "", text, guide);
        return passages;
    }

    private static void add(List<HelpPassage> passages, HelpPage page, String title, List<String> headings,
            String anchor, String description, StringBuilder text, String guide) {
        String body = text.toString().strip();
        boolean linksOnly = !headings.isEmpty() && LINKS_ONLY.contains(headings.getLast().toLowerCase());
        if (linksOnly || (body.isEmpty() && description.isEmpty())) {
            return;
        }
        passages.add(new HelpPassage(page.section(), page.slug(), title == null ? page.slug() : title, headings,
                anchor, description, body, guide));
    }
}
