package com.addf.backend.armature.agent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.addf.backend.armature.help.HelpPassage;
import com.addf.backend.armature.help.HelpSearch;
import tools.jackson.databind.json.JsonMapper;

/**
 * The Sources card under a reply that drew on help (SPEC-INC-18, 18c): the guide's sections the reply links to, and the
 * ones it was given but did not link. The list comes from the server, so every entry is a real section, whatever the
 * model wrote. A help link in the reply that names no section in the catalog is listed as invalid, so a host shows it as
 * plain words: a streamed reply cannot be taken back, so the host does this, not the server.
 */
final class HelpSources {

    static final String COMPONENT = "help-sources";
    static final int MOST_READ = 3;

    private static final Pattern MARKDOWN_LINK = Pattern.compile("\\[([^\\]]*)]\\((/help/[^)\\s]*)\\)");

    private HelpSources() {
    }

    /** The card for this reply, or none when the turn was given no help and links none. */
    static Optional<AgentUiPart> part(int id, String reply, List<HelpPassage> offered, HelpSearch search,
            JsonMapper json) {
        Map<String, HelpPassage> cited = new LinkedHashMap<>();
        Set<String> invalid = new LinkedHashSet<>();
        Matcher link = HelpSearch.LINK.matcher(reply == null ? "" : reply);
        while (link.find()) {
            Optional<HelpPassage> passage = search.passage(link.group());
            if (passage.isPresent()) {
                cited.putIfAbsent(passage.get().key(), passage.get());
            } else {
                invalid.add(link.group());
            }
        }
        List<HelpPassage> read = offered.stream().filter(passage -> !cited.containsKey(passage.key()))
                .collect(java.util.stream.Collectors.toMap(HelpPassage::key, passage -> passage, (a, b) -> a,
                        LinkedHashMap::new))
                .values().stream().limit(MOST_READ).toList();
        if (cited.isEmpty() && read.isEmpty() && invalid.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("cited", entries(cited.values(), search));
        payload.put("read", entries(read, search));
        payload.put("invalidLinks", List.copyOf(invalid));
        return Optional.of(new AgentUiPart(id, "component", null, COMPONENT, json.writeValueAsString(payload)));
    }

    /**
     * Each entry: its title and place, its link on this deployment ({@code href}), the help panel's topic and anchor,
     * its guide, and where the guides site publishes it ({@code site}, absent for a capability's page).
     */
    private static List<Map<String, String>> entries(Iterable<HelpPassage> passages, HelpSearch search) {
        List<Map<String, String>> entries = new ArrayList<>();
        for (HelpPassage passage : passages) {
            Map<String, String> entry = new LinkedHashMap<>();
            entry.put("title", passage.title());
            entry.put("heading", passage.heading());
            entry.put("href", passage.href());
            entry.put("guide", passage.guide());
            entry.put("topic", passage.page());
            entry.put("anchor", passage.anchor());
            search.sitePath(passage).ifPresent(site -> entry.put("site", site));
            entries.add(entry);
        }
        return entries;
    }

    /** The reply with each markdown link to a section the catalog does not have turned back into its words. */
    static String withoutInvalidLinks(String reply, HelpSearch search) {
        if (reply == null) {
            return "";
        }
        Matcher link = MARKDOWN_LINK.matcher(reply);
        StringBuilder out = new StringBuilder();
        while (link.find()) {
            boolean valid = HelpSearch.LINK.matcher(link.group(2)).matches()
                    && search.passage(link.group(2)).isPresent();
            link.appendReplacement(out, Matcher.quoteReplacement(valid ? link.group() : link.group(1)));
        }
        link.appendTail(out);
        return out.toString();
    }

    /** What the person reads when no model can answer but the guide can. */
    static String guideOnly(HelpPassage passage) {
        String text = passage.text().length() > 800 ? passage.text().substring(0, 800) + "..." : passage.text();
        return "The assistant is not available right now. This is what the guide says:\n\n**" + passage.heading()
                + "**\n\n" + text.strip() + "\n\n[" + passage.title() + "](" + passage.href() + ")";
    }
}
