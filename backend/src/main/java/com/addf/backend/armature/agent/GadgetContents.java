package com.addf.backend.armature.agent;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardRow;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.datasource.GadgetDataService;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ProblemException;

import tools.jackson.databind.json.JsonMapper;

/**
 * What the gadgets on a board say and show, for the assistant (SPEC-INC-15, 15a): the words in their settings, and
 * the data they draw, read as the person through the same {@link GadgetDataService} their screen uses. Without it
 * the assistant knows a board only by its gadgets' titles, and cannot describe it.
 */
@Component
class GadgetContents {

    private static final int MAX_WORDS = 2_000;
    private static final int MAX_DATA = 700;
    /** Reading many slow services must not hold the conversation up: past this, data is left unread, and said to be. */
    private static final Duration DATA_BUDGET = Duration.ofSeconds(6);
    /** What a page would fetch from elsewhere as soon as it is shown. */
    private static final Pattern EMBED = Pattern.compile(
            "!\\[|<\\s*/?\\s*(img|picture|source|video|audio|iframe|object|embed|svg|image|style|link|script|base|form|input)\\b|url\\s*\\(",
            Pattern.CASE_INSENSITIVE);

    private final GadgetLibrary library;
    private final GadgetDataService data;
    private final JsonMapper json;

    GadgetContents(GadgetLibrary library, GadgetDataService data, JsonMapper json) {
        this.library = library;
        this.data = data;
        this.json = json;
    }

    /** Every gadget's contents by its id. */
    Map<String, Map<String, Object>> of(Actor actor, Board board) {
        long deadline = System.nanoTime() + DATA_BUDGET.toNanos();
        Map<String, Map<String, Object>> contents = new LinkedHashMap<>();
        for (BoardRow row : board.rows()) {
            for (int column = 0; column < row.layout().columnCount(); column++) {
                for (GadgetInstance gadget : board.column(row.id(), column)) {
                    contents.put(gadget.id(), of(actor, gadget, System.nanoTime() < deadline));
                }
            }
        }
        return contents;
    }

    private Map<String, Object> of(Actor actor, GadgetInstance gadget, boolean timeLeft) {
        Map<String, Object> contents = new LinkedHashMap<>();
        Map<String, Object> words = new LinkedHashMap<>();
        // The library's own labels, such as "Legend" or "Value", say nothing about this board. A Text gadget's do: they are on screen.
        Map<String, Object> placeholders = gadget.type().startsWith("Text") ? Map.of() : library.editable(gadget.type(), Map.of());
        library.editable(gadget.type(), gadget.properties()).forEach((key, value) -> {
            if (value instanceof String text && !text.isBlank() && !key.equals("title") && !value.equals(placeholders.get(key))) {
                words.put(key, shortened(text, MAX_WORDS));
            }
        });
        if (data.dataSource(gadget).isPresent()) {
            // The typed in values are only the fallback of a gadget with live data, so they would mislead.
            words.keySet().removeIf(key -> !key.equals("subtitle"));
            contents.put("data", timeLeft ? read(actor, gadget) : "not read: the other gadgets took too long");
        } else {
            library.sampleData(gadget.properties()).ifPresent(sample ->
                    contents.put("typedInData", shortened(json.writeValueAsString(sample), MAX_DATA)));
        }
        if (!words.isEmpty()) {
            contents.put("fields", words);
        }
        return contents;
    }

    private String read(Actor actor, GadgetInstance gadget) {
        try {
            return shortened(json.writeValueAsString(data.read(actor, gadget.id()).value()), MAX_DATA);
        } catch (ProblemException unreadable) {
            return "could not be read: " + unreadable.detail();
        }
    }

    /**
     * The gadget a request means by {@code named}: its id, its title, or its type in words, such as "text" or "the
     * text gadget". More than one is no answer, and neither is none.
     */
    static List<GadgetInstance> named(Board board, String named) {
        String wanted = named == null ? "" : named.strip();
        List<GadgetInstance> byId = board.gadget(wanted).stream().toList();
        if (!byId.isEmpty()) {
            return byId;
        }
        List<GadgetInstance> byTitle = board.gadgets().stream()
                .filter(gadget -> !wanted.isEmpty() && wanted.equalsIgnoreCase(gadget.title())).toList();
        if (byTitle.size() == 1) {
            return byTitle;
        }
        String type = plain(wanted);
        List<GadgetInstance> byType = new ArrayList<>(board.gadgets().stream()
                .filter(gadget -> !type.isEmpty() && plain(gadget.type()).equals(type)).toList());
        return byType.isEmpty() ? byTitle : byType;
    }

    private static String plain(String name) {
        return name.toLowerCase(java.util.Locale.ROOT).replaceAll("^(the|my)\\s+", "")
                .replaceAll("[\\s_-]*(gadget|component|widget)$", "").replaceAll("[\\s_-]", "");
    }

    /**
     * Whether {@code after} would show a picture or an embedded page that {@code before} did not. What the assistant
     * writes can come from data that others wrote, and showing such a thing calls the address in it, which could
     * carry what the board says to someone else. People add pictures themselves, in the gadget's editor.
     */
    static boolean addsAnEmbed(Object before, Object after) {
        if (!(after instanceof String text)) {
            return false;
        }
        String known = before instanceof String old ? old : "";
        return text.lines().anyMatch(line -> EMBED.matcher(line).find() && known.lines().noneMatch(line::equals));
    }

    private static String shortened(String text, int length) {
        return text.length() > length ? text.substring(0, length) + "..." : text;
    }
}
