package com.addf.backend.armature.help.internal;

import com.addf.backend.armature.help.HelpPage;

/** Small helpers over a page's raw text. */
final class HelpPageText {

    private HelpPageText() {
    }

    /** The text after its front matter, or all of it when it has none. */
    static String body(String markdown) {
        return HelpPage.parse("", "", markdown).body();
    }

    /** The front matter block as written, with its fences and a closing newline, or empty when there is none. */
    static String frontMatter(String markdown) {
        String text = markdown.replace("\r\n", "\n");
        if (!text.startsWith("---\n")) {
            return "";
        }
        int end = text.indexOf("\n---\n", 3);
        return end < 0 ? "" : text.substring(0, end + "\n---\n".length());
    }
}
