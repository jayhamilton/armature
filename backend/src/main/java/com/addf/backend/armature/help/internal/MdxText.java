package com.addf.backend.armature.help.internal;

import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The developer guide's MDX as plain markdown (SPEC-INC-18, 18a), so the assistant reads what the site shows. A shared
 * snippet ({@code import RunBackend from '../_snippets/run-backend.mdx'} then {@code <RunBackend />}) is put in its
 * place; other imports go; a line that is only an HTML or JSX tag goes; tags around words on one line go and the words
 * stay. Code blocks are left exactly as they are.
 */
final class MdxText {

    private static final Pattern IMPORT = Pattern.compile("^import\\s+(\\w+)\\s+from\\s+['\"]([^'\"]+)['\"];?\\s*$");
    private static final Pattern COMPONENT = Pattern.compile("^\\s*<(\\w+)\\s*/>\\s*$");
    private static final Pattern ONLY_TAGS = Pattern.compile("^\\s*(</?[A-Za-z][^>]*>\\s*)+$");
    private static final Pattern TAG = Pattern.compile("</?[A-Za-z][^>]*>");

    private MdxText() {
    }

    /**
     * @param body the page's body, without front matter
     * @param snippet reads an imported file by the path the import names, or returns null when there is none
     */
    static String toMarkdown(String body, Function<String, String> snippet) {
        Map<String, String> imported = new java.util.HashMap<>();
        StringBuilder out = new StringBuilder();
        boolean inCode = false;
        for (String line : body.split("\n", -1)) {
            if (line.stripLeading().startsWith("```")) {
                inCode = !inCode;
                out.append(line).append('\n');
                continue;
            }
            if (inCode) {
                out.append(line).append('\n');
                continue;
            }
            Matcher importLine = IMPORT.matcher(line);
            if (importLine.matches()) {
                String text = snippet.apply(importLine.group(2));
                if (text != null) {
                    imported.put(importLine.group(1), toMarkdown(HelpPageText.body(text), snippet).strip());
                }
                continue;
            }
            Matcher component = COMPONENT.matcher(line);
            if (component.matches()) {
                String text = imported.get(component.group(1));
                if (text != null) {
                    out.append(text).append('\n');
                }
                continue;
            }
            if (ONLY_TAGS.matcher(line).matches()) {
                continue;
            }
            out.append(TAG.matcher(line).replaceAll("")).append('\n');
        }
        return out.toString().replaceAll("\n{3,}", "\n\n");
    }
}
