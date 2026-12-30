package com.addf.backend.armature.help.internal;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The ids the guides site gives headings, so a citation can link straight to a section. Docusaurus makes them with
 * {@code github-slugger}: the heading's text in lower case, every character that is not a letter, a mark, a digit, a
 * connector, a space, or a hyphen removed, and spaces turned into hyphens. A heading may set its own id with
 * {@code {#id}}. The second heading with the same id on a page gets {@code -1}, the third {@code -2}.
 *
 * <p>One instance per page, since the numbering of repeated headings counts within a page.
 */
final class Anchors {

    private static final Pattern EXPLICIT = Pattern.compile("\\s*\\{#([^}\\s]+)}\\s*$");
    private static final Pattern NOT_KEPT = Pattern.compile("[^\\p{L}\\p{M}\\p{N}\\p{Pc} -]");
    private static final Pattern LINK = Pattern.compile("!?\\[([^\\]]*)]\\([^)]*\\)");
    private static final Pattern EMPHASIS = Pattern.compile("(\\*\\*|__|\\*|_|`|~~)");

    private final Map<String, Integer> seen = new HashMap<>();

    /** The id for the next heading on the page with this text, as markdown. */
    String next(String heading) {
        Matcher explicit = EXPLICIT.matcher(heading);
        if (explicit.find()) {
            return explicit.group(1);
        }
        String base = slug(plain(heading));
        String id = base;
        Integer count = seen.get(base);
        if (count != null) {
            do {
                count++;
                id = base + "-" + count;
            } while (seen.containsKey(id));
            seen.put(base, count);
        }
        seen.putIfAbsent(id, 0);
        return id;
    }

    /** The heading's text as a reader sees it: links by their words, no emphasis marks, no explicit id. */
    static String plain(String heading) {
        String text = EXPLICIT.matcher(heading).replaceAll("");
        text = LINK.matcher(text).replaceAll("$1");
        return EMPHASIS.matcher(text).replaceAll("").strip();
    }

    static String slug(String text) {
        return NOT_KEPT.matcher(text.toLowerCase(Locale.ROOT)).replaceAll("").replace(' ', '-');
    }
}
